#ifndef EMBER_VULKAN_UNAVAILABLE_H
#define EMBER_VULKAN_UNAVAILABLE_H
/* LWJGL may resolve the *entire* GLFWVulkan table just to query support.
 * This is a negative capability response, not an emulated Vulkan loader.
 * All supported ABIs use 64-bit opaque handles. Do not require a Vulkan SDK.
 */
#if !defined(VK_VERSION_1_0)
typedef struct VkInstance_T *VkInstance;
typedef struct VkPhysicalDevice_T *VkPhysicalDevice;
typedef struct VkSurfaceKHR_T *VkSurfaceKHR;
typedef struct VkAllocationCallbacks VkAllocationCallbacks;
typedef GLFWvkproc (*PFN_vkGetInstanceProcAddr)(VkInstance, const char *);
typedef int32_t VkResult;
#define VK_ERROR_INITIALIZATION_FAILED (-3)
#endif

#if defined(__APPLE__)
// LWJGL 3.2.2 writes the path here before its capability check on macOS.
// Never follow the pointer: this backend does not open a Vulkan library.
GLFWAPI const char *_glfw_vulkan_library = NULL;
#endif

static void ember_no_vulkan(void) {
    last_error = video_acquired ? GLFW_API_UNAVAILABLE : GLFW_NOT_INITIALIZED;
    last_description = video_acquired ? "Ember SDL is an OpenGL backend" : "GLFW is not initialized";
    if (errorcb) errorcb(last_error, last_description);
}

GLFWAPI void glfwInitVulkanLoader(PFN_vkGetInstanceProcAddr loader) { (void)loader; }
GLFWAPI int glfwVulkanSupported(void) {
    if (!video_acquired) ember_no_vulkan();
    return GLFW_FALSE;
}
GLFWAPI const char **glfwGetRequiredInstanceExtensions(uint32_t *count) {
    if (count) *count = 0;
    ember_no_vulkan();
    return NULL;
}
GLFWAPI GLFWvkproc glfwGetInstanceProcAddress(VkInstance instance, const char *name) {
    (void)instance; (void)name;
    ember_no_vulkan();
    return NULL;
}
GLFWAPI int glfwGetPhysicalDevicePresentationSupport(VkInstance instance, VkPhysicalDevice device,
                                                      uint32_t queue_family) {
    (void)instance; (void)device; (void)queue_family;
    ember_no_vulkan();
    return GLFW_FALSE;
}
GLFWAPI VkResult glfwCreateWindowSurface(VkInstance instance, GLFWwindow *window,
                                         const VkAllocationCallbacks *allocator, VkSurfaceKHR *surface) {
    (void)instance; (void)window; (void)allocator;
    if (surface) *surface = NULL;
    ember_no_vulkan();
    return VK_ERROR_INITIALIZATION_FAILED;
}
#endif
