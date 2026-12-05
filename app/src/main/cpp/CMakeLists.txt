cmake_minimum_required(VERSION 3.18.1)
project("espeakbridge")

file(GLOB ESPEAK_SOURCES
    "${CMAKE_CURRENT_SOURCE_DIR}/espeak-ng/src/libespeak-ng/*.c"
    "${CMAKE_CURRENT_SOURCE_DIR}/espeak-ng/src/ucd-tools/src/*.c"
)
list(FILTER ESPEAK_SOURCES EXCLUDE REGEX ".*(sPlayer|wavegen_sonic|klatt).*\\.c$")

add_library(espeakbridge SHARED
    native-lib.cpp
    ${ESPEAK_SOURCES}
)

target_include_directories(espeakbridge PRIVATE
    espeak-ng
    espeak-ng/src/include
    espeak-ng/src/include/compat
    espeak-ng/src/libespeak-ng
    espeak-ng/src/ucd-tools/src/include
)

target_compile_definitions(espeakbridge PRIVATE
    HAVE_CONFIG_H=1
    PACKAGE_VERSION="1.52"
    PATH_ESPEAK_DATA="/data/data/com.example.offlinecallchat/files/espeak-ng-data"
    USE_ASYNC=0
    USE_MBROLA=0
    USE_LIBSONIC=0
    USE_LIBPCAUDIO=0
)

find_library(log-lib log)
target_link_libraries(espeakbridge ${log-lib})
