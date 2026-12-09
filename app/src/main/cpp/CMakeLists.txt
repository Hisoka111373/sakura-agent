cmake_minimum_required(VERSION 3.22.1)
project(sakura_llm LANGUAGES C CXX)

if(NOT DEFINED LLAMA_SRC OR NOT EXISTS "${LLAMA_SRC}/CMakeLists.txt")
    message(FATAL_ERROR "Run scripts/fetch-llama.sh before compiling. LLAMA_SRC must point to the pinned llama.cpp checkout.")
endif()

set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
set(LLAMA_BUILD_COMMON OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE OFF CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL OFF CACHE BOOL "" FORCE)
set(GGML_CPU_ALL_VARIANTS OFF CACHE BOOL "" FORCE)
set(GGML_CPU_ARM_ARCH "armv8-a" CACHE STRING "Baseline for broad ARM64 compatibility" FORCE)
set(GGML_CPU_KLEIDIAI OFF CACHE BOOL "" FORCE)
set(GGML_VULKAN OFF CACHE BOOL "" FORCE)
set(GGML_CUDA OFF CACHE BOOL "" FORCE)
set(LLAMA_OPENSSL OFF CACHE BOOL "" FORCE)

# AGP debug builds otherwise compile CPU inference without optimization (-O0).
# Keep the Java APK debug-signable, but optimize every native dependency.
add_compile_options(-O3)

add_subdirectory("${LLAMA_SRC}" "${CMAKE_BINARY_DIR}/llama.cpp")
# whisper.cpp is compiled straight into our library and reuses llama.cpp's ggml (same ggml 0.29.0),
# so two copies of ggml never end up in the APK.
if(NOT DEFINED WHISPER_SRC OR NOT EXISTS "${WHISPER_SRC}/src/whisper.cpp")
    message(FATAL_ERROR "Run scripts/fetch-whisper.sh before compiling. WHISPER_SRC must point to the pinned whisper.cpp checkout.")
endif()
add_library(sakura_llm SHARED sakura_llm.cpp sakura_whisper.cpp
    "${WHISPER_SRC}/src/whisper.cpp" "${WHISPER_SRC}/src/aneforge/whisper-aneforge.cpp")
target_include_directories(sakura_llm PRIVATE "${WHISPER_SRC}/include" "${WHISPER_SRC}/src")
target_compile_definitions(sakura_llm PRIVATE WHISPER_VERSION="pinned")
target_compile_features(sakura_llm PRIVATE cxx_std_17)
target_compile_options(sakura_llm PRIVATE -Wall -Wextra)
target_link_options(sakura_llm PRIVATE "-Wl,-z,max-page-size=16384")
target_link_libraries(sakura_llm PRIVATE llama ggml android log)
