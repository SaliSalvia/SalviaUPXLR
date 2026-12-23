//
// Created by Zhenxiang Chen on 06/02/23.
//

#ifndef SUPERIMAGE_IMAGE_TILE_INTERPRETER_H
#define SUPERIMAGE_IMAGE_TILE_INTERPRETER_H

#include <exception>

#include "MNN/Interpreter.hpp"

#include "jni_common/mnn_model.h"

#include "image_dimensions.h"

#define REALESRGAN_IMAGE_CHANNELS 3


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
    ImageTileInterpreter(const mnn_model* model, const image_dimensions tile_dimensions);
    ~ImageTileInterpreter();

    const image_dimensions tile_dimensions;

    float* input_buffer;
    float* output_buffer;

    void inference() const;

private:
    MNN::Interpreter* interpreter = nullptr;
    MNN::Session* session = nullptr;
    MNN::Tensor* interpreter_input = nullptr;
    MNN::Tensor* interpreter_output = nullptr;
    MNN::Tensor* input_tensor = nullptr;
    MNN::Tensor* output_tensor = nullptr;
};

#endif //SUPERIMAGE_IMAGE_TILE_INTERPRETER_H
