#ifndef EMBER_KEYMAP_H
#define EMBER_KEYMAP_H

/* Map physical positions, not layout-dependent character events. Both native
 * dispatch and Java batch records use this exact function. The keypad zero
 * follows nine in SDL but precedes one in GLFW. Do not merge the key ranges. */
static int keymap(SDL_Scancode s) {
    if (s >= SDL_SCANCODE_A && s <= SDL_SCANCODE_Z) return GLFW_KEY_A + (s - SDL_SCANCODE_A);
    if (s >= SDL_SCANCODE_1 && s <= SDL_SCANCODE_9) return GLFW_KEY_1 + (s - SDL_SCANCODE_1);
    if (s >= SDL_SCANCODE_F1 && s <= SDL_SCANCODE_F12) return GLFW_KEY_F1 + (s - SDL_SCANCODE_F1);
    if (s >= SDL_SCANCODE_F13 && s <= SDL_SCANCODE_F24) return GLFW_KEY_F13 + (s - SDL_SCANCODE_F13);
    if (s >= SDL_SCANCODE_KP_1 && s <= SDL_SCANCODE_KP_9) return GLFW_KEY_KP_1 + (s - SDL_SCANCODE_KP_1);
    switch (s) {
        case SDL_SCANCODE_KP_0: return GLFW_KEY_KP_0;
        case SDL_SCANCODE_KP_PERIOD: return GLFW_KEY_KP_DECIMAL;
        case SDL_SCANCODE_KP_DIVIDE: return GLFW_KEY_KP_DIVIDE;
        case SDL_SCANCODE_KP_MULTIPLY: return GLFW_KEY_KP_MULTIPLY;
        case SDL_SCANCODE_KP_MINUS: return GLFW_KEY_KP_SUBTRACT;
        case SDL_SCANCODE_KP_PLUS: return GLFW_KEY_KP_ADD;
        case SDL_SCANCODE_KP_ENTER: return GLFW_KEY_KP_ENTER;
        case SDL_SCANCODE_KP_EQUALS: return GLFW_KEY_KP_EQUAL;
        case SDL_SCANCODE_APPLICATION: return GLFW_KEY_MENU;
        case SDL_SCANCODE_0: return GLFW_KEY_0;
        case SDL_SCANCODE_SPACE: return GLFW_KEY_SPACE;
        case SDL_SCANCODE_ESCAPE: return GLFW_KEY_ESCAPE;
        case SDL_SCANCODE_TAB: return GLFW_KEY_TAB;
        case SDL_SCANCODE_BACKSPACE: return GLFW_KEY_BACKSPACE;
        case SDL_SCANCODE_INSERT: return GLFW_KEY_INSERT;
        case SDL_SCANCODE_DELETE: return GLFW_KEY_DELETE;
        case SDL_SCANCODE_RIGHT: return GLFW_KEY_RIGHT;
        case SDL_SCANCODE_LEFT: return GLFW_KEY_LEFT;
        case SDL_SCANCODE_DOWN: return GLFW_KEY_DOWN;
        case SDL_SCANCODE_UP: return GLFW_KEY_UP;
        case SDL_SCANCODE_HOME: return GLFW_KEY_HOME;
        case SDL_SCANCODE_END: return GLFW_KEY_END;
        case SDL_SCANCODE_PAGEUP: return GLFW_KEY_PAGE_UP;
        case SDL_SCANCODE_PAGEDOWN: return GLFW_KEY_PAGE_DOWN;
        case SDL_SCANCODE_CAPSLOCK: return GLFW_KEY_CAPS_LOCK;
        case SDL_SCANCODE_SCROLLLOCK: return GLFW_KEY_SCROLL_LOCK;
        case SDL_SCANCODE_NUMLOCKCLEAR: return GLFW_KEY_NUM_LOCK;
        case SDL_SCANCODE_PRINTSCREEN: return GLFW_KEY_PRINT_SCREEN;
        case SDL_SCANCODE_PAUSE: return GLFW_KEY_PAUSE;
        case SDL_SCANCODE_RETURN: return GLFW_KEY_ENTER;
        case SDL_SCANCODE_LSHIFT: return GLFW_KEY_LEFT_SHIFT;
        case SDL_SCANCODE_RSHIFT: return GLFW_KEY_RIGHT_SHIFT;
        case SDL_SCANCODE_LCTRL: return GLFW_KEY_LEFT_CONTROL;
        case SDL_SCANCODE_RCTRL: return GLFW_KEY_RIGHT_CONTROL;
        case SDL_SCANCODE_LALT: return GLFW_KEY_LEFT_ALT;
        case SDL_SCANCODE_RALT: return GLFW_KEY_RIGHT_ALT;
        case SDL_SCANCODE_LGUI: return GLFW_KEY_LEFT_SUPER;
        case SDL_SCANCODE_RGUI: return GLFW_KEY_RIGHT_SUPER;
        case SDL_SCANCODE_MINUS: return GLFW_KEY_MINUS;
        case SDL_SCANCODE_EQUALS: return GLFW_KEY_EQUAL;
        case SDL_SCANCODE_LEFTBRACKET: return GLFW_KEY_LEFT_BRACKET;
        case SDL_SCANCODE_RIGHTBRACKET: return GLFW_KEY_RIGHT_BRACKET;
        case SDL_SCANCODE_BACKSLASH: return GLFW_KEY_BACKSLASH;
        case SDL_SCANCODE_SEMICOLON: return GLFW_KEY_SEMICOLON;
        case SDL_SCANCODE_APOSTROPHE: return GLFW_KEY_APOSTROPHE;
        case SDL_SCANCODE_GRAVE: return GLFW_KEY_GRAVE_ACCENT;
        case SDL_SCANCODE_COMMA: return GLFW_KEY_COMMA;
        case SDL_SCANCODE_PERIOD: return GLFW_KEY_PERIOD;
        case SDL_SCANCODE_SLASH: return GLFW_KEY_SLASH;
        default: return GLFW_KEY_UNKNOWN;
    }
}
#endif
