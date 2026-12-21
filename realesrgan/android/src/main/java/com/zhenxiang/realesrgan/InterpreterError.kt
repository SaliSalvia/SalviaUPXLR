package com.zhenxiang.realesrgan

enum class InterpreterError {

    UNKNOWN,

    /**
     * MNN model failed to load
     */
    CREATE_INTERPRETER,

    /**
     * Required MNN backends not available or invalid config
     */
    CREATE_SESSION,

    /**
     * The JVM could not lock the bitmap pixels for the native call
     */
    BITMAP_LOCK,

    /**
     * Not enough heap memory for the input, output or model buffers
     */
    OUT_OF_MEMORY,

    /**
     * The selected file is not a readable image
     */
    INPUT_IMAGE,

    /**
     * The output image could not be written to the gallery
     */
    SAVE_OUTPUT;

    companion object {

        /**
         * Convert from ImageTileInterpreterException::Error value to enum
         */
        fun fromNativeErrorEnum(value: Int?): InterpreterError = when (value) {
            1 -> CREATE_INTERPRETER
            2 -> CREATE_SESSION
            3 -> BITMAP_LOCK
            4 -> OUT_OF_MEMORY
            5 -> INPUT_IMAGE
            6 -> SAVE_OUTPUT
            else -> UNKNOWN
        }
    }
}
