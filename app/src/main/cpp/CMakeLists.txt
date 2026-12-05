cmake_minimum_required(VERSION 3.10.2)
project("espeakbridge")

set(CMAKE_CXX_STANDARD 11)
set(CMAKE_C_STANDARD 11)

add_definitions(-DGGML_USE_CPU -DNDEBUG -O3)

# הגדרות eSpeak NG
set(ESPEAK_DIR ${CMAKE_SOURCE_DIR}/espeak-ng)
file(GLOB ESPEAK_SOURCES
    "${ESPEAK_DIR}/src/libespeak-ng/*.c"
    "${ESPEAK_DIR}/src/ucd-tools/src/*.c"
)
list(FILTER ESPEAK_SOURCES EXCLUDE REGEX ".*(mbrola|sPlayer|wavegen_pca|speech_pca).*")

include_directories(
    ${ESPEAK_DIR}
    ${ESPEAK_DIR}/src/include
    ${ESPEAK_DIR}/src/include/compat
    ${ESPEAK_DIR}/src/ucd-tools/src/include
    ${CMAKE_SOURCE_DIR}/whisper
)

add_library(espeakbridge SHARED
    native-lib.cpp
    ${ESPEAK_SOURCES}
    whisper/ggml.c
    whisper/ggml-alloc.c
    whisper/ggml-backend.c
    whisper/ggml-quants.c
    whisper/whisper.cpp
)

target_compile_definitions(espeakbridge PRIVATE
    LIBESPEAK_NG_EXPORT=1
    PACKAGE_VERSION="1.51"
)

find_library(log-lib log)

target_link_libraries(espeakbridge
    ${log-lib}
)
