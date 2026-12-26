//
// Optimized for adaptive tile sizes up to 256px, persistent GPU shader cache,
// FP16 precision, fast tuning, session reuse, and thermal awareness.
//

#ifndef SUPERIMAGE_IMAGE_TILE_INTERPRETER_H
#define SUPERIMAGE_IMAGE_TILE_INTERPRETER_H

#include <exception>
#include <string>

#include "MNN/Interpreter.hpp"

#include "jni_common/mnn_model.h"

#include "image_dimensions.h"

#define REALESRGAN_IMAGE_CHANNELS 3

enum BackendMode {
    BACKEND_AUTO = 0,
    BACKEND_VULKAN = 1,
    BACKEND_OPENCL = 2,
    BACKEND_CPU = 3
};

class ImageTileInterpreterException : public std::exception {

public:

    enum Error {
        CreateInterpreterFailed = 1,
        CreateBackendFailed = 2
    };

    const Error error;

    ImageTileInterpreterException(Error error) : error(error) {}

    const char* what() const noexcept override {
        switch (error) {
            case Error::CreateInterpreterFailed:
                return "Failed to create MNN interpreter";
            case Error::CreateBackendFailed:
                return "Failed to create MNN backend";
            default:
                return "Unknown MNN error";
        }
    }
};

class ImageTileInterpreter {

public:
    ImageTileInterpreter(
            const mnn_model* model,
            const image_dimensions tile_dimensions,
            int backend_mode = BACKEND_AUTO,
            bool high_power = false,
            const char* cache_dir = nullptr,
            int model_id = -1);
    ~ImageTileInterpreter();

    const image_dimensions tile_dimensions;
    const int requested_backend_mode;
    const bool high_power;
    const int model_id;
    const char* active_backend = "CPU";

    float* input_buffer = nullptr;
    float* output_buffer = nullptr;

    bool matches(int target_model_id, int target_w, int target_h, int target_backend_mode, bool target_high_power) const {
        return model_id >= 0
               && model_id == target_model_id
               && tile_dimensions.width == target_w
               && tile_dimensions.height == target_h
               && requested_backend_mode == target_backend_mode
               && high_power == target_high_power;
    }

    void inference() const;

private:
    MNN::Interpreter* interpreter = nullptr;
    MNN::Session* session = nullptr;
    MNN::Tensor* interpreter_input = nullptr;
    MNN::Tensor* interpreter_output = nullptr;
    MNN::Tensor* input_tensor = nullptr;
    MNN::Tensor* output_tensor = nullptr;
    std::string cache_file_path;
};

#endif //SUPERIMAGE_IMAGE_TILE_INTERPRETER_H
