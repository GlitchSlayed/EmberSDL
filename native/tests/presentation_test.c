#include "../presentation.h"
#include <stdio.h>
#include <stdlib.h>
#define CHECK(expr) do { if (!(expr)) { fprintf(stderr, "%s:%d: %s\n", __FILE__, __LINE__, #expr); exit(1); } } while (0)
static int rejects, requested[3], calls, actual;
static bool setter(int i) { requested[calls++] = i; return calls > rejects; }
static bool getter(int *i) { *i = actual; return true; }
static bool unreadable(int *i) { (void)i; return false; }

int main(void) {
    for (int i = -1; i <= 3; ++i) {
        CHECK(ember_requested_interval(i, EMBER_GAME, false) == i);
        CHECK(ember_requested_interval(i, EMBER_GAME, true) == (i == 1 ? -1 : i));
        CHECK(ember_requested_interval(i, EMBER_SYNC, true) == 1);
        CHECK(ember_requested_interval(i, EMBER_IMMEDIATE, true) == 0);
    }
    EmberInterval a = {0}, b = {0};
    actual = 1; rejects = 1;
    CHECK(ember_negotiate(&a, 1, EMBER_GAME, true, setter, getter));
    CHECK(calls == 2 && requested[0] == -1 && requested[1] == 1);
    CHECK(a.effective == 1 && a.fallback == EMBER_ADAPTIVE_FALLBACK);
    calls = 0; rejects = 1;
    CHECK(ember_negotiate(&b, 1, EMBER_IMMEDIATE, false, setter, getter));
    CHECK(calls == 2 && requested[0] == 0 && requested[1] == 1);
    CHECK(b.fallback == EMBER_GAME_FALLBACK && a.requested == -1);
    calls = 0; rejects = 0;
    CHECK(ember_negotiate(&b, 0, EMBER_GAME, false, setter, getter));
    CHECK(b.effective == 1 && b.fallback == EMBER_DRIVER_OVERRIDE);
    calls = 0;
    CHECK(ember_negotiate(&b, 1, EMBER_SYNC, true, setter, unreadable));
    CHECK(b.effective == EMBER_INTERVAL_UNKNOWN && b.fallback == EMBER_OK);
    calls = 0; rejects = 3;
    CHECK(!ember_negotiate(&b, 1, EMBER_GAME, true, setter, getter));
    CHECK(calls == 2 && b.fallback == EMBER_UNAVAILABLE);
    calls = 0;
    CHECK(!ember_negotiate(&b, 0, EMBER_GAME, false, setter, getter));
    CHECK(calls == 1 && b.effective == EMBER_INTERVAL_UNKNOWN);
    CHECK(ember_wait_budget(-1) == 1 && ember_wait_budget(8) == 8 && ember_wait_budget(1000) == 50);
    EmberTimings t = {0};
    ember_sample(&t, 123456, 10000); ember_sample(&t, 120000, 13000);
    CHECK(t.frames == 2 && t.swap_ns == 243456 && t.wait_ns == 23000);
    CHECK(t.max_swap_ns == 123456 && t.max_wait_ns == 13000);
    puts("PASS: game/forced/tear-aware swap policy, fallback, driver status, budget and timing math");
    return 0;
}
