#ifndef EMBER_PRESENTATION_H
#define EMBER_PRESENTATION_H

#include <stdbool.h>
#include <stdint.h>
#include <limits.h>

enum { EMBER_GAME = 0, EMBER_SYNC = 1, EMBER_IMMEDIATE = 2 };
enum { EMBER_OK = 0, EMBER_ADAPTIVE_FALLBACK, EMBER_GAME_FALLBACK,
       EMBER_UNAVAILABLE, EMBER_DRIVER_OVERRIDE };
enum { EMBER_INTERVAL_UNKNOWN = INT_MIN };

typedef struct {
    int game, requested, effective, fallback;
    bool initialized;
} EmberInterval;

typedef struct {
    uint64_t swap_ns, wait_ns, max_swap_ns, max_wait_ns;
    unsigned frames;
} EmberTimings;

static inline int ember_requested_interval(int game, int mode, bool adaptive) {
    if (mode == EMBER_IMMEDIATE) return 0;
    if (mode == EMBER_SYNC) return 1;
    // Respect a game's own 0, -1 and multi-refresh requests.
    return adaptive && game == 1 ? -1 : game;
}

/* The SDL functions are passed in so negotiation can be regression-tested
   without a display. Querying the driver is not a scanout measurement. */
static inline bool ember_negotiate(EmberInterval *state, int game, int mode, bool adaptive,
                                   bool (*set)(int), bool (*get)(int *)) {
    state->initialized = true;
    state->game = game;
    state->requested = ember_requested_interval(game, mode, adaptive);
    state->effective = EMBER_INTERVAL_UNKNOWN;
    state->fallback = EMBER_OK;
    int accepted = state->requested;
    if (!set(accepted)) {
        if (accepted == -1) {
            accepted = 1;
            state->fallback = EMBER_ADAPTIVE_FALLBACK;
        } else if (mode != EMBER_GAME && accepted != game) {
            accepted = game;
            state->fallback = EMBER_GAME_FALLBACK;
        } else {
            state->fallback = EMBER_UNAVAILABLE;
            return false;
        }
        if (!set(accepted)) {
            state->fallback = EMBER_UNAVAILABLE;
            return false;
        }
    }
    int observed;
    if (get && get(&observed)) {
        state->effective = observed;
        if (observed != accepted) state->fallback = EMBER_DRIVER_OVERRIDE;
    }
    return true;
}

static inline int ember_wait_budget(int value) {
    return value < 1 ? 1 : value > 50 ? 50 : value;
}

static inline void ember_sample(EmberTimings *t, uint64_t swap_ns, uint64_t wait_ns) {
    ++t->frames;
    t->swap_ns += swap_ns;
    t->wait_ns += wait_ns;
    if (swap_ns > t->max_swap_ns) t->max_swap_ns = swap_ns;
    if (wait_ns > t->max_wait_ns) t->max_wait_ns = wait_ns;
}

#endif
