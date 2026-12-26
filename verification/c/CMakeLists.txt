# A C app that uses the packed mpv library: cmake -DCMAKE_PREFIX_PATH=<the unpacked archive>.
cmake_minimum_required(VERSION 3.20)
project(play C)

find_package(mpv 2 CONFIG REQUIRED)
add_executable(play main.c)
target_link_libraries(play PRIVATE mpv::mpv)
if(WIN32)
  # Windows finds a DLL beside the program.
  add_custom_command(TARGET play POST_BUILD COMMAND ${CMAKE_COMMAND} -E copy $<TARGET_FILE:mpv::mpv> $<TARGET_FILE_DIR:play>)
endif()
enable_testing()
add_test(NAME play COMMAND play)
