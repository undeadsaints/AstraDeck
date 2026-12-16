cmake_minimum_required(VERSION 3.22.1)

project(astradeck_core LANGUAGES C CXX)

add_library(astradeck_core SHARED
        libretro_host.cpp)

target_compile_features(astradeck_core PRIVATE cxx_std_17)
target_compile_options(astradeck_core PRIVATE -O2 -fno-exceptions -fno-rtti)

find_library(log-lib log)
find_library(android-lib android)
find_library(aaudio-lib aaudio)
find_library(egl-lib EGL)
find_library(gles-lib GLESv3)

target_link_libraries(astradeck_core PRIVATE
        ${log-lib}
        ${android-lib}
        ${aaudio-lib}
        ${egl-lib}
        ${gles-lib})
