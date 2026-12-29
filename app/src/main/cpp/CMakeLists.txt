cmake_minimum_required(VERSION 3.22)
project(msiguard LANGUAGES CXX)

add_library(msiguard SHARED native_guard.cpp)

target_compile_features(msiguard PRIVATE cxx_std_17)

target_compile_options(msiguard PRIVATE
        -O2
        -fvisibility=hidden
        -fvisibility-inlines-hidden
        -fstack-protector-strong
        -D_FORTIFY_SOURCE=2
        -fno-exceptions
        -fno-rtti
        -Wall
        -Wextra
)

target_link_options(msiguard PRIVATE
        -Wl,-z,relro
        -Wl,-z,now
        -Wl,--gc-sections
        -Wl,--exclude-libs,ALL
)
