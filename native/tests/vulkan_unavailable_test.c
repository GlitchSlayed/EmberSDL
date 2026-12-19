#define GLFW_INCLUDE_NONE
#include "../glfw3.h"
#include <stdbool.h>
#include <stddef.h>
#include <stdio.h>

static int last_error, reported;
static const char *last_description;
static void report(int error, const char *text) { if (text && *text) reported = error; }
static GLFWerrorfun errorcb = report;
static bool video_acquired;

#include "../vulkan_unavailable.h"

#define CHECK(x) do { if (!(x)) return __LINE__; } while (0)

int main(void) {
    uint32_t count = 10;
    VkSurfaceKHR surface = (VkSurfaceKHR)(uintptr_t)42;
    glfwInitVulkanLoader(NULL);
    CHECK(!glfwVulkanSupported() && reported == GLFW_NOT_INITIALIZED);
    video_acquired = true;
    reported = 0;
    CHECK(!glfwVulkanSupported() && !reported);
    CHECK(!glfwGetRequiredInstanceExtensions(&count) && count == 0);
    CHECK(last_error == GLFW_API_UNAVAILABLE && reported == GLFW_API_UNAVAILABLE);
    CHECK(!glfwGetInstanceProcAddress(NULL, "vkCreateInstance"));
    CHECK(!glfwGetPhysicalDevicePresentationSupport(NULL, NULL, 0));
    CHECK(glfwCreateWindowSurface(NULL, NULL, NULL, &surface) == VK_ERROR_INITIALIZATION_FAILED);
    CHECK(!surface);
    puts("PASS: negative Vulkan capability checks, errors and empty outputs");
    return 0;
}
