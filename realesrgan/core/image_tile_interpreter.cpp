//
// Optimized MNN backend creation with FP16 precision, persistent shader cache,
// fast GPU tuning, thermal-aware power mode, and clean fallback.
//

#include <string>
#include <thread>

#include "image_tile_interpreter.h"

namespace {

std::string build_cache_path(const char* cache_dir, const char* backend_tag, const int model_id) {
    if (cache_dir == nullptr || cache_dir[0] == '\0') {
        return {};
    }
    std::string path(cache_dir);
    if (!path.empty() && path.back() != '/') {
        path.push_back('/');
    }
    path += "mnn_cache_";
    path += backend_tag;
    path += "_m";
    path += std::to_string(model_id);
    path += ".bin";
    return path;
}

/**
 * Create a session for the given backend.
 * Uses FP16 (Precision_Low) and fast GPU tuning for lower latency and heat.
 */
MNN::Session* create_session(
        MNN::Interpreter* interpreter,
        const MNNForwardType forward_type,
        const MNNForwardType backup_type,
        const bool high_power,
        const bool is_gpu_backend) {
    MNN::ScheduleConfig config;
    MNN::BackendConfig backendConfig;
    backendConfig.memory = high_power ? MNN::BackendConfig::Memory_High : MNN::BackendConfig::Memory_Normal;
    backendConfig.power = high_power ? MNN::BackendConfig::Power_High : MNN::BackendConfig::Power_Normal;
    backendConfig.precision = MNN::BackendConfig::Precision_Low;
    config.backendConfig = &backendConfig;
    config.type = forward_type;
    if (backup_type != MNN_FORWARD_CPU) {
        config.backupType = backup_type;
    }
#if defined(MNN_GPU_TUNING_FAST) && defined(MNN_GPU_MEMORY_BUFFER)
    if (is_gpu_backend) {
        config.mode = MNN_GPU_TUNING_FAST | MNN_GPU_MEMORY_BUFFER;
    }
#else
    (void) is_gpu_backend;
#endif
    const unsigned int hw_threads = std::thread::hardware_concurrency();
    config.numThread = hw_threads > 0 ? hw_threads : 4;
    return interpreter->createSession(config);
}

}

ImageTileInterpreter::ImageTileInterpreter(
        const mnn_model* model,
        const image_dimensions tile_dimensions,
        const int backend_mode,
        const bool high_power,
        const char* cache_dir,
        const int model_id)
        : tile_dimensions(tile_dimensions),
          requested_backend_mode(backend_mode),
          high_power(high_power),
          model_id(model_id) {
    interpreter = MNN::Interpreter::createFromBuffer(model->data, model->size);
    if (interpreter == nullptr) {
        throw ImageTileInterpreterException(ImageTileInterpreterException::Error::CreateInterpreterFailed);
    }

    auto try_create_gpu = [&](const MNNForwardType primary,
                              const MNNForwardType backup,
                              const char* tag) -> MNN::Session* {
        const std::string candidate_cache = build_cache_path(cache_dir, tag, model_id);
        if (!candidate_cache.empty()) {
            interpreter->setCacheFile(candidate_cache.c_str());
        }
        MNN::Session* created = create_session(interpreter, primary, backup, high_power, true);
        if (created != nullptr) {
            active_backend = tag;
            cache_file_path = candidate_cache;
        }
        return created;
    };

    if (backend_mode == BACKEND_CPU) {
        session = create_session(interpreter, MNN_FORWARD_CPU, MNN_FORWARD_CPU, high_power, false);
        if (session != nullptr) active_backend = "CPU";
    } else if (backend_mode == BACKEND_OPENCL) {
        session = try_create_gpu(MNN_FORWARD_OPENCL, MNN_FORWARD_CPU, "OpenCL");
        if (session == nullptr) {
            session = create_session(interpreter, MNN_FORWARD_CPU, MNN_FORWARD_CPU, high_power, false);
            if (session != nullptr) active_backend = "CPU";
        }
    } else if (backend_mode == BACKEND_VULKAN) {
        session = try_create_gpu(MNN_FORWARD_VULKAN, MNN_FORWARD_OPENCL, "Vulkan");
        if (session == nullptr) {
            session = create_session(interpreter, MNN_FORWARD_CPU, MNN_FORWARD_CPU, high_power, false);
            if (session != nullptr) active_backend = "CPU";
        }
    } else {
        // AUTO: prefer Vulkan GPU, then OpenCL, then CPU.
        session = try_create_gpu(MNN_FORWARD_VULKAN, MNN_FORWARD_OPENCL, "Vulkan");
        if (session == nullptr) {
            session = try_create_gpu(MNN_FORWARD_OPENCL, MNN_FORWARD_CPU, "OpenCL");
        }
        if (session == nullptr) {
            session = create_session(interpreter, MNN_FORWARD_CPU, MNN_FORWARD_CPU, high_power, false);
            if (session != nullptr) active_backend = "CPU";
        }
    }

    if (session == nullptr) {
        MNN::Interpreter::destroy(interpreter);
        interpreter = nullptr;
        throw ImageTileInterpreterException(ImageTileInterpreterException::Error::CreateBackendFailed);
    }

    interpreter_input = interpreter->getSessionInput(session, nullptr);
    interpreter->resizeTensor(
            interpreter_input,
            1,
            REALESRGAN_IMAGE_CHANNELS,
            tile_dimensions.width,
            tile_dimensions.height);
    interpreter->resizeSession(session);
    interpreter_output = interpreter->getSessionOutput(session, nullptr);

    if (interpreter_input == nullptr || interpreter_output == nullptr) {
        interpreter->releaseSession(session);
        session = nullptr;
        MNN::Interpreter::destroy(interpreter);
        interpreter = nullptr;
        throw ImageTileInterpreterException(ImageTileInterpreterException::Error::CreateInterpreterFailed);
    }

    // Persist compiled GPU shaders/tuning so subsequent images and launches skip warm-up.
    if (!cache_file_path.empty()) {
        interpreter->updateCacheFile(session);
    }

    input_tensor = new MNN::Tensor(interpreter_input, MNN::Tensor::CAFFE);
    output_tensor = new MNN::Tensor(interpreter_output, MNN::Tensor::CAFFE);

    input_buffer = input_tensor->host<float>();
    output_buffer = output_tensor->host<float>();
}

void ImageTileInterpreter::inference() const {
    interpreter_input->copyFromHostTensor(input_tensor);
    interpreter->runSession(session);
    interpreter_output->copyToHostTensor(output_tensor);
}

ImageTileInterpreter::~ImageTileInterpreter() {
    if (input_tensor != nullptr) {
        MNN::Tensor::destroy(input_tensor);
        input_tensor = nullptr;
    }
    if (output_tensor != nullptr) {
        MNN::Tensor::destroy(output_tensor);
        output_tensor = nullptr;
    }
    if (session != nullptr) {
        interpreter->releaseSession(session);
        session = nullptr;
    }
    if (interpreter != nullptr) {
        MNN::Interpreter::destroy(interpreter);
        interpreter = nullptr;
    }
}
