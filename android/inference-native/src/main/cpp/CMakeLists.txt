cmake_minimum_required(VERSION 3.22.1)

project("solson_llama" VERSION 1.0.0 LANGUAGES C CXX)

set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Ensure 16 KB ELF LOAD segment alignment on all produced shared libraries
add_link_options(-Wl,-z,max-page-size=16384)

if(DEFINED ANDROID_ABI)
    if(ANDROID_ABI STREQUAL "arm64-v8a")
        set(GGML_SYSTEM_ARCH "ARM")
    else()
        message(FATAL_ERROR "SolSon only targets arm64-v8a, got: ${ANDROID_ABI}")
    endif()
endif()

set(LLAMA_SRC "${CMAKE_CURRENT_LIST_DIR}/llama.cpp")
add_subdirectory("${LLAMA_SRC}" build-llama)

add_library(solson_llama SHARED
    solson_llama_jni.cpp
)

target_include_directories(solson_llama PRIVATE
    "${LLAMA_SRC}"
    "${LLAMA_SRC}/common"
    "${LLAMA_SRC}/include"
    "${LLAMA_SRC}/ggml/include"
    "${LLAMA_SRC}/ggml/src"
)

target_link_options(solson_llama PRIVATE -Wl,-z,max-page-size=16384)

target_link_libraries(solson_llama
    llama
    llama-common
    android
    log
)
