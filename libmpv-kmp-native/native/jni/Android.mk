LOCAL_PATH:= $(call my-dir)

ifeq ($(TARGET_ARCH_ABI),armeabi-v7a)
PREFIX = $(PREFIX32)
endif
ifeq ($(TARGET_ARCH_ABI),arm64-v8a)
PREFIX = $(PREFIX64)
endif
ifeq ($(TARGET_ARCH_ABI),x86_64)
PREFIX = $(PREFIX_X64)
endif
ifeq ($(TARGET_ARCH_ABI),x86)
PREFIX = $(PREFIX_X86)
endif

# libmpv, which both runs link against.
include $(CLEAR_VARS)
LOCAL_MODULE := libmpv
LOCAL_SRC_FILES := $(PREFIX)/lib/libmpv.so
LOCAL_EXPORT_C_INCLUDES := $(PREFIX)/include
include $(PREBUILT_SHARED_LIBRARY)

ifeq ($(LIBMPV_KMP_RENDER),)
# The first run: the core AAR's libraries, at the API level Application.mk sets.

include $(CLEAR_VARS)
LOCAL_MODULE := libswresample
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libpostproc
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
# only include if library file exists
ifneq (,$(wildcard $(LOCAL_SRC_FILES)))
include $(PREBUILT_SHARED_LIBRARY)
endif

include $(CLEAR_VARS)
LOCAL_MODULE := libavutil
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libavcodec
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libavformat
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libswscale
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libavfilter
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)
LOCAL_MODULE := libavdevice
LOCAL_SRC_FILES := $(PREFIX)/lib/$(LOCAL_MODULE).so
LOCAL_EXPORT_C_INCLUDES := $(PREFIX)/include
include $(PREBUILT_SHARED_LIBRARY)

include $(CLEAR_VARS)

LOCAL_MODULE    := libmpv_kmp_jni
# Hidden by default: only the JNIEXPORT functions leave the library.
LOCAL_CFLAGS    := -Wall -Wextra -Werror -fvisibility=hidden
LOCAL_CPPFLAGS  += -std=c++20 -fvisibility-inlines-hidden
LOCAL_LDFLAGS   += -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384
LOCAL_SRC_FILES := \
	mpv_kmp.cpp \
	mpv_kmp_android.cpp \
	node_codec.cpp \
	render_sw.cpp \
	stream_cb.cpp \
	utf8.cpp
LOCAL_SHARED_LIBRARIES := avcodec mpv

include $(BUILD_SHARED_LIBRARY)

else
# The second run (LIBMPV_KMP_RENDER=1, APP_PLATFORM=android-26, from jni.sh): the canvas module's
# render library. AHardwareBuffer and libnativewindow start at API 26.

include $(CLEAR_VARS)
LOCAL_MODULE := mpv_kmp_render
LOCAL_SRC_FILES := ../../../libmpv-kmp-canvas/native/render.cpp
LOCAL_CFLAGS    := -Wall -Wextra -Werror -fvisibility=hidden
LOCAL_CPPFLAGS  += -std=c++20 -fvisibility-inlines-hidden
LOCAL_SHARED_LIBRARIES := mpv
LOCAL_LDLIBS := -lEGL -lGLESv3 -lnativewindow -landroid
LOCAL_LDFLAGS := -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384
include $(BUILD_SHARED_LIBRARY)

endif
