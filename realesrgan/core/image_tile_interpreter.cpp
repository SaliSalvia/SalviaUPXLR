//
// Created by Zhenxiang Chen on 06/02/23.
//

#include <thread>

#include "image_tile_interpreter.h"

namespace {

/**
 * Create a session for the given backend.
 *
 * @param forward_type backend to use
 * @param backup_type backend to use when [forward_type] is unavailable. Pass
 * [MNN_FORWARD_CPU] to disable the fallback.
 */
MNN::Session* create_session(
        MNN::Interpreter* interpreter,
        const MNNForwardType forward_type,
        const MNNForwardType backup_type) {
    MNN::ScheduleConfig config;
    MNN::BackendConfig backendConfig;
    backendConfig.memory = MNN::BackendConfig::Memory_High;
    backendConfig.power = MNN::BackendConfig::Power_High;
    backendConfig.precision = MNN::BackendConfig::Precision_Low;
    config.backendConfig = &backendConfig;
    config.type = forward_type;
    if (backup_type != MNN_FORWARD_CPU) {
        config.backupType = backup_type;
    }
    config.numThread = std::thread::hardware_concurrency();
    return interpreter->createSession(config);
}

}

ImageTileInterpreter::ImageTileInterpreter(
        const mnn_model* model,
        const image_dimensions tile_dimensions) : tile_dimensions(tile_dimensions) {
    interpreter = MNN::Interpreter::createFromBuffer(model->data, model->size);
    if (interpreter == nullptr) {
        throw ImageTileInterpreterException(ImageTileInterpreterException::Error::CreateInterpreterFailed);
    }

    // Prefer the GPU, then OpenCL, then the CPU so the job still runs on devices
    // without Vulkan or a working OpenCL driver.
    session = create_session(interpreter, MNN_FORWARD_VULKAN, MNN_FORWARD_OPENCL);
    if (session == nullptr) {
        session = create_session(interpreter, MNN_FORWARD_OPENCL, MNN_FORWARD_CPU);
    }
    if (session == nullptr) {
        session = create_session(interpreter, MNN_FORWARD_CPU, MNN_FORWARD_CPU);
    }
    if (session == nullptr) {
        MNN::Interpreter::destroy(interpreter);
        interpreter = nullptr;
        throw ImageTileInterpreterException(ImageTileInterpreterException::Error::CreateBackendFailed);
    }

    interpreter_input = interpreter->getSessionInput(session, nullptr);
    // We store matrix as row major so ignore MNN default tensor orientation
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

    input_tensor = new MNN::Tensor(interpreter_input, MNN::Tensor::CAFFE);
    output_tensor = new MNN::Tensor(interpreter_output, MNN::Tensor::CAFFE);

    input_buffer = input_tensor->host<float>();
    output_buffer = output_tensor->host<float>();
}

void ImageTileInterpreter::inference() const {
    // Feed data to the interpreter
    interpreter_input->copyFromHostTensor(input_tensor);

    // Run the interpreter
    interpreter->runSession(session);

    // Extract result from interpreter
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
