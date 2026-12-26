package com.zhenxiang.superimage.home

import com.zhenxiang.realesrgan.InterpreterError
import com.zhenxiang.superimage.R

fun errorMessageRes(error: Int): Int = when (InterpreterError.fromNativeErrorEnum(error)) {
    InterpreterError.CREATE_INTERPRETER -> R.string.error_create_interpreter
    InterpreterError.CREATE_SESSION -> R.string.error_no_backend
    InterpreterError.BITMAP_LOCK -> R.string.error_bitmap_lock
    InterpreterError.OUT_OF_MEMORY -> R.string.error_out_of_memory
    InterpreterError.INPUT_IMAGE -> R.string.error_input
    InterpreterError.SAVE_OUTPUT -> R.string.error_save_output
    InterpreterError.UNKNOWN -> R.string.error_unknown
}
