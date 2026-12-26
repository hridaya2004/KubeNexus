#include <jni.h>
#include <stdbool.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

#include <pthread.h>

#include <ghostty/vt.h>

// Snapshot header layout (LE i32 fields):
//   0  cols
//   1  rows
//   2  cursor_x
//   3  cursor_y
//   4  cursor_visible
//   5  default_bg_r
//   6  default_bg_g
//   7  default_bg_b
//   8  default_fg_r
//   9  default_fg_g
//  10  default_fg_b
//  11  extras_offset (byte offset to grapheme extras section, 0 if none)
//  12  viewport_scroll_y (screen.y of the content at viewport row 0; stable
//      content coordinate that changes as the viewport scrolls, so the host
//      can remap a content-tracking selection anchor across scrolls)
//  13  app_handles_selection_drag (1 when the running app has enabled a
//      drag-reporting mouse mode — DECSET 1002/1003 — so the host forwards
//      long-press drag gestures to the app instead of starting a client-side
//      grid selection. This is what lets tmux/zellij perform their own
//      pane-scoped selection.)
#define SNAPSHOT_HEADER_I32_COUNT 14
#define SNAPSHOT_CELL_SIZE_BYTES 11
// Flag bit set on a cell whose codepoint has additional grapheme codepoints
// in the extras section.
#define CELL_FLAG_HAS_GRAPHEME (1u << 6)
// Flag bit set on spacer cells that belong to a wide glyph cluster.
// These are serialized with codepoint=32 but should not force a shaping
// run break between neighboring glyph cells.
#define CELL_FLAG_SPACER (1u << 7)
// Kitty Unicode graphics placeholder (U+10EEEE). These cells only mark where an
// image is composited; we blank them so the raw glyph never shows through a gap
// the image doesn't fully cover.
#define KITTY_PLACEHOLDER_CP 0x10EEEEu
// Upper bound for queued replies to the remote side (device attributes, cursor position,
// size reports, encoded mouse events). Kotlin drains the queue after every write, so this
// only matters if draining stalls, e.g. output full of query sequences with no session.
#define MAX_PTY_WRITE_BYTES (64 * 1024)
#define MAX_GRAPHEME_CODEPOINTS 64

typedef struct {
    uint8_t *data;
    size_t len;
    size_t cap;
} Bytes;

typedef struct {
    GhosttyTerminal terminal;
    GhosttyRenderState render_state;
    GhosttyRenderStateRowIterator row_iterator;
    GhosttyRenderStateRowCells row_cells;
    GhosttyKeyEncoder key_encoder;
    GhosttyKeyEvent key_event;
    GhosttyMouseEncoder mouse_encoder;
    GhosttyMouseEvent mouse_event;
    uint32_t mouse_modes;
    uint16_t cols;
    uint16_t rows;
    uint32_t cell_width;
    uint32_t cell_height;
    Bytes snapshot;
    Bytes snapshot_extras;
    Bytes pty_writes;
} Terminal;

static bool bytesReserve(Bytes *bytes, size_t cap) {
    if (cap <= bytes->cap) return true;
    size_t new_cap = bytes->cap ? bytes->cap : 256;
    while (new_cap < cap) new_cap *= 2;
    uint8_t *data = realloc(bytes->data, new_cap);
    if (!data) return false;
    bytes->data = data;
    bytes->cap = new_cap;
    return true;
}

static bool bytesAppend(Bytes *bytes, const void *src, size_t len) {
    if (!bytesReserve(bytes, bytes->len + len)) return false;
    if (len > 0) memcpy(bytes->data + bytes->len, src, len);
    bytes->len += len;
    return true;
}

static void bytesFree(Bytes *bytes) {
    free(bytes->data);
    *bytes = (Bytes){0};
}

static void putI32(uint8_t *dst, int32_t value) {
    uint32_t v = (uint32_t)value;
    dst[0] = (uint8_t)v;
    dst[1] = (uint8_t)(v >> 8);
    dst[2] = (uint8_t)(v >> 16);
    dst[3] = (uint8_t)(v >> 24);
}

static bool bytesAppendU32(Bytes *bytes, uint32_t value) {
    uint8_t le[4];
    putI32(le, (int32_t)value);
    return bytesAppend(bytes, le, sizeof(le));
}

#define MAX_TERMINAL_DIMENSION 1000
#define MAX_CELL_PIXELS 1000
#define MAX_SCROLLBACK_LINES 100000
#define MAX_SCREEN_PIXELS 100000

/// Returns value when it lies within [minimum, maximum], otherwise fallback.
static int32_t boundedOr(jint value, int32_t minimum, int32_t maximum, int32_t fallback) {
    return (value < minimum || value > maximum) ? fallback : (int32_t)value;
}

/// Handles are raw pointers, so a stale or forged one would be a use-after-free. Live terminals
/// are listed here and a handle that is not in the list resolves to NULL, which every entry
/// point already treats as "no terminal".
static pthread_mutex_t registry_lock = PTHREAD_MUTEX_INITIALIZER;
static Terminal **registry = NULL;
static size_t registry_len = 0;
static size_t registry_cap = 0;

static bool registryAdd(Terminal *term) {
    bool added = false;
    pthread_mutex_lock(&registry_lock);
    if (registry_len == registry_cap) {
        size_t cap = registry_cap ? registry_cap * 2 : 4;
        Terminal **grown = realloc(registry, cap * sizeof(*grown));
        if (grown) {
            registry = grown;
            registry_cap = cap;
        }
    }
    if (registry_len < registry_cap) {
        registry[registry_len++] = term;
        added = true;
    }
    pthread_mutex_unlock(&registry_lock);
    return added;
}

static bool registryRemove(Terminal *term) {
    bool removed = false;
    pthread_mutex_lock(&registry_lock);
    for (size_t i = 0; i < registry_len; i++) {
        if (registry[i] == term) {
            registry[i] = registry[--registry_len];
            removed = true;
            break;
        }
    }
    pthread_mutex_unlock(&registry_lock);
    return removed;
}

static bool registryContains(const Terminal *term) {
    bool found = false;
    pthread_mutex_lock(&registry_lock);
    for (size_t i = 0; i < registry_len; i++) {
        if (registry[i] == term) {
            found = true;
            break;
        }
    }
    pthread_mutex_unlock(&registry_lock);
    return found;
}

static Terminal *fromHandle(jlong handle) {
    Terminal *term = (Terminal *)(uintptr_t)handle;
    return term && registryContains(term) ? term : NULL;
}

static bool modeGet(GhosttyTerminal terminal, GhosttyMode mode) {
    GhosttyTerminalModeConfig config = {.mode = mode, .value = false};
    return ghostty_terminal_get(terminal, GHOSTTY_TERMINAL_DATA_MODE, &config) == GHOSTTY_SUCCESS && config.value;
}

static void appendPtyWrite(Terminal *term, const void *data, size_t len) {
    if (len == 0 || len > MAX_PTY_WRITE_BYTES - term->pty_writes.len) return;
    bytesAppend(&term->pty_writes, data, len);
}

static jbyteArray jniBytes(JNIEnv *env, const void *data, size_t len) {
    if (len > (size_t)INT32_MAX) return NULL;
    jbyteArray out = (*env)->NewByteArray(env, (jsize)len);
    if (!out) return NULL;
    if (len > 0) {
        (*env)->SetByteArrayRegion(env, out, 0, (jsize)len, (const jbyte *)data);
        if ((*env)->ExceptionCheck(env)) {
            (*env)->DeleteLocalRef(env, out);
            return NULL;
        }
    }
    return out;
}

static jbyteArray jniEmptyBytes(JNIEnv *env) {
    return (*env)->NewByteArray(env, 0);
}

/// Returns the contents of a Java string as standard UTF-8 in a malloc'd, NUL-terminated buffer.
///
/// GetStringUTFChars yields Java's *modified* UTF-8, which encodes characters outside the
/// BMP (emoji, many CJK extensions) as two 3-byte surrogate halves and U+0000 as C0 80, so
/// sending it to a remote shell garbles those characters. This reads the UTF-16 contents and
/// converts them properly. Returns NULL for a null string or one with unpaired surrogates.
static char *jstringToUtf8(JNIEnv *env, jstring str, size_t *out_len) {
    if (!str) return NULL;
    jsize len = (*env)->GetStringLength(env, str);
    // Copied out rather than pinned: a failure here leaves no Java exception behind, with which the
    // caller could not go on to create its result.
    jchar *units = malloc((size_t)len * sizeof(jchar) + 1);
    char *out = malloc((size_t)len * 3 + 1);
    if (!units || !out) {
        free(units);
        free(out);
        return NULL;
    }
    (*env)->GetStringRegion(env, str, 0, len, units);

    size_t n = 0;
    bool ok = true;
    for (jsize i = 0; i < len; i++) {
        uint32_t cp = units[i];
        if (cp >= 0xD800 && cp <= 0xDBFF) {
            if (i + 1 >= len || units[i + 1] < 0xDC00 || units[i + 1] > 0xDFFF) {
                ok = false;
                break;
            }
            cp = 0x10000 + ((cp - 0xD800) << 10) + (units[++i] - 0xDC00);
        } else if (cp >= 0xDC00 && cp <= 0xDFFF) {
            ok = false;
            break;
        }

        if (cp < 0x80) {
            out[n++] = (char)cp;
        } else if (cp < 0x800) {
            out[n++] = (char)(0xC0 | (cp >> 6));
            out[n++] = (char)(0x80 | (cp & 0x3F));
        } else if (cp < 0x10000) {
            out[n++] = (char)(0xE0 | (cp >> 12));
            out[n++] = (char)(0x80 | ((cp >> 6) & 0x3F));
            out[n++] = (char)(0x80 | (cp & 0x3F));
        } else {
            out[n++] = (char)(0xF0 | (cp >> 18));
            out[n++] = (char)(0x80 | ((cp >> 12) & 0x3F));
            out[n++] = (char)(0x80 | ((cp >> 6) & 0x3F));
            out[n++] = (char)(0x80 | (cp & 0x3F));
        }
    }
    free(units);
    if (!ok) {
        free(out);
        return NULL;
    }
    out[n] = 0;
    *out_len = n;
    return out;
}

static void onWritePty(GhosttyTerminal terminal, void *userdata, const uint8_t *data, size_t len) {
    (void)terminal;
    appendPtyWrite(userdata, data, len);
}

static bool onDeviceAttributes(GhosttyTerminal terminal, void *userdata, GhosttyDeviceAttributes *out) {
    (void)terminal;
    (void)userdata;
    memset(out, 0, sizeof(*out));
    out->primary.conformance_level = GHOSTTY_DA_CONFORMANCE_VT220;
    out->primary.features[0] = GHOSTTY_DA_FEATURE_ANSI_COLOR;
    out->primary.num_features = 1;
    out->secondary.device_type = GHOSTTY_DA_DEVICE_TYPE_VT220;
    return true;
}

static bool onSize(GhosttyTerminal terminal, void *userdata, GhosttySizeReportSize *out) {
    (void)terminal;
    Terminal *term = userdata;
    out->rows = term->rows;
    out->columns = term->cols;
    out->cell_width = term->cell_width > 0 ? term->cell_width : 1;
    out->cell_height = term->cell_height > 0 ? term->cell_height : 1;
    return true;
}

static GhosttyString onXtversion(GhosttyTerminal terminal, void *userdata) {
    (void)terminal;
    (void)userdata;
    static const char version[] = "ghostty 1";
    return (GhosttyString){.ptr = (const uint8_t *)version, .len = sizeof(version) - 1};
}

static void syncMouseEncoder(Terminal *term) {
    const GhosttyMode mouse_modes[] = {
        GHOSTTY_MODE_MOUSE_EVENT_X10,    GHOSTTY_MODE_MOUSE_EVENT_NORMAL,      GHOSTTY_MODE_MOUSE_EVENT_BUTTON,
        GHOSTTY_MODE_MOUSE_EVENT_ANY,    GHOSTTY_MODE_MOUSE_FORMAT_UTF8,       GHOSTTY_MODE_MOUSE_FORMAT_SGR,
        GHOSTTY_MODE_MOUSE_FORMAT_URXVT, GHOSTTY_MODE_MOUSE_FORMAT_SGR_PIXELS,
    };
    uint32_t modes = 0;
    for (size_t i = 0; i < sizeof(mouse_modes) / sizeof(mouse_modes[0]); i++) {
        if (modeGet(term->terminal, mouse_modes[i])) modes |= 1u << i;
    }
    modes |= 1u << 31;
    if (modes == term->mouse_modes) return;
    term->mouse_modes = modes;
    ghostty_mouse_encoder_set_from_terminal(term->mouse_encoder, term->terminal);
}

static size_t encodeMouse(GhosttyMouseEncoder encoder, GhosttyMouseEvent event, uint8_t *buf, size_t buf_len) {
    size_t written = 0;
    if (ghostty_mouse_encoder_encode(encoder, event, buf, buf_len, &written) != GHOSTTY_SUCCESS) return 0;
    return written;
}

static void destroyTerminal(Terminal *term) {
    if (!term) return;
    if (term->mouse_event) ghostty_mouse_event_free(term->mouse_event);
    if (term->mouse_encoder) ghostty_mouse_encoder_free(term->mouse_encoder);
    if (term->key_event) ghostty_key_event_free(term->key_event);
    if (term->key_encoder) ghostty_key_encoder_free(term->key_encoder);
    if (term->row_cells) ghostty_render_state_row_cells_free(term->row_cells);
    if (term->row_iterator) ghostty_render_state_row_iterator_free(term->row_iterator);
    if (term->render_state) ghostty_render_state_free(term->render_state);
    if (term->terminal) ghostty_terminal_free(term->terminal);
    bytesFree(&term->snapshot);
    bytesFree(&term->snapshot_extras);
    bytesFree(&term->pty_writes);
    free(term);
}

static Terminal *createTerminal(jint cols, jint rows, jint max_scrollback) {
    Terminal *term = calloc(1, sizeof(Terminal));
    if (!term) return NULL;
    term->cols = (uint16_t)boundedOr(cols, 1, MAX_TERMINAL_DIMENSION, 80);
    term->rows = (uint16_t)boundedOr(rows, 1, MAX_TERMINAL_DIMENSION, 24);
    term->cell_width = 1;
    term->cell_height = 1;

    if (ghostty_terminal_new(NULL, &term->terminal, term->cols, term->rows) != GHOSTTY_SUCCESS ||
        ghostty_render_state_new(NULL, &term->render_state) != GHOSTTY_SUCCESS ||
        ghostty_render_state_row_iterator_new(NULL, &term->row_iterator) != GHOSTTY_SUCCESS ||
        ghostty_render_state_row_cells_new(NULL, &term->row_cells) != GHOSTTY_SUCCESS ||
        ghostty_key_encoder_new(NULL, &term->key_encoder) != GHOSTTY_SUCCESS ||
        ghostty_key_event_new(NULL, &term->key_event) != GHOSTTY_SUCCESS ||
        ghostty_mouse_encoder_new(NULL, &term->mouse_encoder) != GHOSTTY_SUCCESS ||
        ghostty_mouse_event_new(NULL, &term->mouse_event) != GHOSTTY_SUCCESS) {
        destroyTerminal(term);
        return NULL;
    }

    GhosttyTerminal t = term->terminal;
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_USERDATA, term);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_WRITE_PTY, (const void *)onWritePty);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_DEVICE_ATTRIBUTES, (const void *)onDeviceAttributes);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_SIZE, (const void *)onSize);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_XTVERSION, (const void *)onXtversion);

    size_t scrollback = (size_t)boundedOr(max_scrollback, 0, MAX_SCROLLBACK_LINES, 10000);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_SCROLLBACK_MAX_LINES, &scrollback);

    uint64_t image_limit = 64ull * 1024 * 1024;
    bool off = false;
    bool on = true;
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_KITTY_IMAGE_STORAGE_LIMIT, &image_limit);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_KITTY_IMAGE_MEDIUM_FILE, &off);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_KITTY_IMAGE_MEDIUM_TEMP_FILE, NULL);
    ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_KITTY_IMAGE_MEDIUM_SHARED_MEM, &on);

    // DEC private mode 2027 makes the VT layer width-collapse grapheme clusters
    // instead of summing per-codepoint wcwidth values.
    GhosttyTerminalModeConfig grapheme_mode = {.mode = GHOSTTY_MODE_GRAPHEME_CLUSTER, .value = true};
    if (ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_MODE_DEFAULT, &grapheme_mode) != GHOSTTY_SUCCESS) {
        ghostty_terminal_set(t, GHOSTTY_TERMINAL_OPT_MODE, &grapheme_mode);
    }

    GhosttyMouseEncoderSize size = GHOSTTY_INIT_SIZED(GhosttyMouseEncoderSize);
    size.screen_width = 1;
    size.screen_height = 1;
    size.cell_width = 1;
    size.cell_height = 1;
    ghostty_mouse_encoder_set(term->mouse_encoder, GHOSTTY_MOUSE_ENCODER_OPT_SIZE, &size);

    ghostty_render_state_update(term->render_state, term->terminal);
    return term;
}

static void putRgb(uint8_t *dst, GhosttyColorRgb rgb) {
    dst[0] = rgb.r;
    dst[1] = rgb.g;
    dst[2] = rgb.b;
}

static int32_t viewportScrollY(GhosttyTerminal terminal) {
    GhosttyPoint top = {.tag = GHOSTTY_POINT_TAG_VIEWPORT, .value = {.coordinate = {.x = 0, .y = 0}}};
    GhosttyGridRef ref = {0};
    if (ghostty_terminal_grid_ref(terminal, top, &ref) != GHOSTTY_SUCCESS) return 0;
    GhosttyPointCoordinate screen = {0};
    if (ghostty_terminal_point_from_grid_ref(terminal, &ref, GHOSTTY_POINT_TAG_SCREEN, &screen) != GHOSTTY_SUCCESS) {
        return 0;
    }
    return (int32_t)screen.y;
}

static uint8_t *buildTextSnapshot(Terminal *term, size_t *out_size) {
    ghostty_render_state_update(term->render_state, term->terminal);

    uint16_t cols = 0;
    uint16_t rows = 0;
    ghostty_render_state_get(term->render_state, GHOSTTY_RENDER_STATE_DATA_COLS, &cols);
    ghostty_render_state_get(term->render_state, GHOSTTY_RENDER_STATE_DATA_ROWS, &rows);
    GhosttyRenderStateCursor cursor = GHOSTTY_INIT_SIZED(GhosttyRenderStateCursor);
    ghostty_render_state_get(term->render_state, GHOSTTY_RENDER_STATE_DATA_CURSOR, &cursor);
    GhosttyRenderStateColors colors = GHOSTTY_INIT_SIZED(GhosttyRenderStateColors);
    ghostty_render_state_get(term->render_state, GHOSTTY_RENDER_STATE_DATA_COLORS, &colors);

    const size_t header_size = SNAPSHOT_HEADER_I32_COUNT * sizeof(int32_t);
    const size_t base_size = header_size + (size_t)cols * rows * SNAPSHOT_CELL_SIZE_BYTES;
    Bytes *snapshot = &term->snapshot;
    snapshot->len = 0;
    if (!bytesReserve(snapshot, base_size)) return NULL;
    snapshot->len = base_size;
    memset(snapshot->data, 0, base_size);
    uint8_t *buf = snapshot->data;

    putI32(buf + 0, cols);
    putI32(buf + 4, rows);
    putI32(buf + 8, cursor.viewport_has_value ? cursor.viewport_x : -1);
    putI32(buf + 12, cursor.viewport_has_value ? cursor.viewport_y : -1);
    putI32(buf + 16, cursor.visible && cursor.viewport_has_value ? 1 : 0);
    putI32(buf + 20, colors.background.r);
    putI32(buf + 24, colors.background.g);
    putI32(buf + 28, colors.background.b);
    putI32(buf + 32, colors.foreground.r);
    putI32(buf + 36, colors.foreground.g);
    putI32(buf + 40, colors.foreground.b);
    // extras_offset (44) gets patched once we know whether extras exist.
    putI32(buf + 48, viewportScrollY(term->terminal));
    // app_handles_selection_drag: 1 only for drag-reporting mouse modes
    // (DECSET 1002/1003). Click-only mouse modes still allow the host to keep
    // its own long-press selection behavior.
    bool drag_reporting = modeGet(term->terminal, GHOSTTY_MODE_MOUSE_EVENT_BUTTON) ||
                          modeGet(term->terminal, GHOSTTY_MODE_MOUSE_EVENT_ANY);
    putI32(buf + 52, drag_reporting ? 1 : 0);

    Bytes *extras = &term->snapshot_extras;
    extras->len = 0;
    uint32_t extras_records = 0;
    uint32_t codepoints[MAX_GRAPHEME_CODEPOINTS];

    if (ghostty_render_state_get(term->render_state, GHOSTTY_RENDER_STATE_DATA_ROW_ITERATOR, &term->row_iterator) !=
        GHOSTTY_SUCCESS) {
        return NULL;
    }
    for (uint16_t y = 0; y < rows && ghostty_render_state_row_iterator_next(term->row_iterator); y++) {
        if (ghostty_render_state_row_get(term->row_iterator, GHOSTTY_RENDER_STATE_ROW_DATA_CELLS, &term->row_cells) !=
            GHOSTTY_SUCCESS) {
            continue;
        }
        for (uint16_t x = 0; x < cols && ghostty_render_state_row_cells_next(term->row_cells); x++) {
            const uint32_t cell_index = (uint32_t)y * cols + x;
            uint8_t *out = buf + header_size + (size_t)cell_index * SNAPSHOT_CELL_SIZE_BYTES;

            GhosttyCell raw = 0;
            ghostty_render_state_row_cells_get(term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_RAW, &raw);
            uint32_t cp = 0;
            GhosttyCellWide wide = GHOSTTY_CELL_WIDE_NARROW;
            ghostty_cell_get(raw, GHOSTTY_CELL_DATA_CODEPOINT, &cp);
            ghostty_cell_get(raw, GHOSTTY_CELL_DATA_WIDE, &wide);
            const bool spacer = wide == GHOSTTY_CELL_WIDE_SPACER_TAIL || wide == GHOSTTY_CELL_WIDE_SPACER_HEAD;

            uint8_t flags = 0;
            GhosttyColorRgb fg = colors.foreground;
            GhosttyColorRgb bg = colors.background;
            bool has_styling = false;
            ghostty_render_state_row_cells_get(term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_HAS_STYLING,
                                               &has_styling);
            if (has_styling) {
                GhosttyStyle style = {0};
                ghostty_render_state_row_cells_get(term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_STYLE, &style);
                if (style.flags & GHOSTTY_STYLE_FLAG_BOLD) flags |= 1u << 0;
                if (style.flags & GHOSTTY_STYLE_FLAG_ITALIC) flags |= 1u << 1;
                if (GHOSTTY_STYLE_UNDERLINE(style) != 0) flags |= 1u << 2;
                if (style.flags & GHOSTTY_STYLE_FLAG_INVERSE) flags |= 1u << 3;
                if (style.flags & GHOSTTY_STYLE_FLAG_BLINK) flags |= 1u << 4;
                if (style.flags & GHOSTTY_STYLE_FLAG_FAINT) flags |= 1u << 5;
                ghostty_render_state_row_cells_get(term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_FG_COLOR, &fg);
            }
            ghostty_render_state_row_cells_get(term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_BG_COLOR, &bg);
            if (spacer) flags |= CELL_FLAG_SPACER;

            // Placeholder cells carry row/column diacritics as grapheme extras; drop
            // them so the combining marks aren't painted (see KITTY_PLACEHOLDER_CP).
            if (!spacer && cp != KITTY_PLACEHOLDER_CP) {
                GhosttyCodepointBuffer graphemes = {.ptr = codepoints, .cap = MAX_GRAPHEME_CODEPOINTS};
                GhosttyResult result = ghostty_render_state_row_cells_get(
                    term->row_cells, GHOSTTY_RENDER_STATE_ROW_CELLS_DATA_GRAPHEMES_BUF, &graphemes);
                if (result == GHOSTTY_SUCCESS && graphemes.len > 1) {
                    flags |= CELL_FLAG_HAS_GRAPHEME;
                    if (!bytesAppendU32(extras, cell_index) || !bytesAppendU32(extras, (uint32_t)graphemes.len - 1)) {
                        return NULL;
                    }
                    for (size_t i = 1; i < graphemes.len; i++) {
                        if (!bytesAppendU32(extras, codepoints[i])) return NULL;
                    }
                    extras_records++;
                }
            }

            const uint32_t serialized_cp = (spacer || cp == 0 || cp == KITTY_PLACEHOLDER_CP) ? 32 : cp;
            putI32(out, (int32_t)serialized_cp);
            putRgb(out + 4, fg);
            putRgb(out + 7, bg);
            out[10] = flags;
        }
    }

    if (extras_records > 0) {
        // Extras section layout:
        //   u32 record_count
        //   For each record:
        //     u32 cell_index
        //     u32 count
        //     u32[count] codepoints
        if (!bytesAppendU32(snapshot, extras_records) || !bytesAppend(snapshot, extras->data, extras->len)) {
            return NULL;
        }
        putI32(snapshot->data + 44, (int32_t)base_size);
    }

    *out_size = snapshot->len;
    return snapshot->data;
}

static jlong nativeCreate(JNIEnv *env, jobject thiz, jint cols, jint rows, jint max_scrollback) {
    (void)env;
    (void)thiz;
    Terminal *term = createTerminal(cols, rows, max_scrollback);
    if (!term) return 0;
    if (!registryAdd(term)) {
        destroyTerminal(term);
        return 0;
    }
    return (jlong)(uintptr_t)term;
}

static void nativeDestroy(JNIEnv *env, jobject thiz, jlong handle) {
    (void)env;
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (term && registryRemove(term)) destroyTerminal(term);
}

static void nativeWriteRemote(JNIEnv *env, jobject thiz, jlong handle, jbyteArray data) {
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term || !data) return;
    jsize len = (*env)->GetArrayLength(env, data);
    if (len <= 0) return;
    jbyte *bytes = (*env)->GetByteArrayElements(env, data, NULL);
    if (!bytes) return;
    ghostty_terminal_vt_write(term->terminal, (const uint8_t *)bytes, (size_t)len);
    (*env)->ReleaseByteArrayElements(env, data, bytes, JNI_ABORT);
    ghostty_render_state_update(term->render_state, term->terminal);
}

static void nativeResize(JNIEnv *env, jobject thiz, jlong handle, jint cols, jint rows, jint cell_width,
                                         jint cell_height) {
    (void)env;
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term) return;
    uint16_t new_cols = (uint16_t)boundedOr(cols, 1, MAX_TERMINAL_DIMENSION, term->cols);
    uint16_t new_rows = (uint16_t)boundedOr(rows, 1, MAX_TERMINAL_DIMENSION, term->rows);
    uint32_t new_cell_width = (uint32_t)boundedOr(cell_width, 1, MAX_CELL_PIXELS, 1);
    uint32_t new_cell_height = (uint32_t)boundedOr(cell_height, 1, MAX_CELL_PIXELS, 1);
    // Also turns off synchronized output and sends the DEC 2048 in-band size
    // report that TUIs like Textual rely on once they disable SIGWINCH.
    if (ghostty_terminal_resize(term->terminal, new_cols, new_rows, new_cell_width, new_cell_height) !=
        GHOSTTY_SUCCESS) {
        return;
    }
    term->cols = new_cols;
    term->rows = new_rows;
    term->cell_width = new_cell_width;
    term->cell_height = new_cell_height;
    ghostty_render_state_update(term->render_state, term->terminal);
}

static void nativeScroll(JNIEnv *env, jobject thiz, jlong handle, jint delta, jfloat x, jfloat y) {
    (void)env;
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term) return;

    // Alternate screen (vim, tmux, less, ...) or any mouse reporting: send wheel
    // events to the application instead of scrolling our own scrollback.
    GhosttyTerminalScreen screen = GHOSTTY_TERMINAL_SCREEN_PRIMARY;
    bool mouse_tracking = false;
    ghostty_terminal_get(term->terminal, GHOSTTY_TERMINAL_DATA_ACTIVE_SCREEN, &screen);
    ghostty_terminal_get(term->terminal, GHOSTTY_TERMINAL_DATA_MOUSE_TRACKING, &mouse_tracking);

    if (screen == GHOSTTY_TERMINAL_SCREEN_ALTERNATE || mouse_tracking) {
        // Negative delta = scroll up (older content) → button 4.
        // Positive delta = scroll down (newer content) → button 5.
        GhosttyMouseButton button = delta < 0 ? GHOSTTY_MOUSE_BUTTON_FOUR : GHOSTTY_MOUSE_BUTTON_FIVE;
        uint32_t count = delta == 0 ? 1 : (uint32_t)(delta < 0 ? -(int64_t)delta : delta);

        // Use the gesture position so mouse-aware programs like tmux route the
        // wheel event to the pane under the user's finger.
        uint32_t width_px = 1;
        uint32_t height_px = 1;
        ghostty_terminal_get(term->terminal, GHOSTTY_TERMINAL_DATA_WIDTH_PX, &width_px);
        ghostty_terminal_get(term->terminal, GHOSTTY_TERMINAL_DATA_HEIGHT_PX, &height_px);
        float max_x = (float)((width_px > 1 ? width_px : 1) - 1);
        float max_y = (float)((height_px > 1 ? height_px : 1) - 1);
        GhosttyMousePosition pos = {
            .x = x < 0 ? 0 : (x > max_x ? max_x : x),
            .y = y < 0 ? 0 : (y > max_y ? max_y : y),
        };

        syncMouseEncoder(term);
        bool released = false;
        ghostty_mouse_encoder_set(term->mouse_encoder, GHOSTTY_MOUSE_ENCODER_OPT_ANY_BUTTON_PRESSED, &released);
        ghostty_mouse_event_set_button(term->mouse_event, button);
        ghostty_mouse_event_set_mods(term->mouse_event, 0);
        ghostty_mouse_event_set_position(term->mouse_event, pos);

        // One press/release pair per step so the app sees the scroll magnitude.
        uint8_t buf[64];
        for (uint32_t i = 0; i < count; i++) {
            ghostty_mouse_event_set_action(term->mouse_event, GHOSTTY_MOUSE_ACTION_PRESS);
            appendPtyWrite(term, buf, encodeMouse(term->mouse_encoder, term->mouse_event, buf, sizeof(buf)));
            ghostty_mouse_event_set_action(term->mouse_event, GHOSTTY_MOUSE_ACTION_RELEASE);
            appendPtyWrite(term, buf, encodeMouse(term->mouse_encoder, term->mouse_event, buf, sizeof(buf)));
        }
    } else {
        GhosttyTerminalScrollViewport scroll = {.tag = GHOSTTY_TERMINAL_SCROLL_VIEWPORT_DELTA,
                                                .value = {.delta = delta}};
        ghostty_terminal_scroll_viewport(term->terminal, scroll);
    }

    ghostty_render_state_update(term->render_state, term->terminal);
}

static jobject nativeSnapshot(JNIEnv *env, jobject thiz, jlong handle) {
    (void)thiz;
    Terminal *term = fromHandle(handle);
    size_t size = 0;
    uint8_t *buffer = term ? buildTextSnapshot(term, &size) : NULL;
    if (!buffer || size == 0) return (*env)->NewDirectByteBuffer(env, NULL, 0);
    return (*env)->NewDirectByteBuffer(env, buffer, (jlong)size);
}

static jbyteArray nativeEncodeKey(JNIEnv *env, jobject thiz, jlong handle, jint key, jint codepoint,
                                                  jint mods, jint action, jstring utf8_jstring) {
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term) return jniEmptyBytes(env);
    if (action < GHOSTTY_KEY_ACTION_RELEASE || action > GHOSTTY_KEY_ACTION_REPEAT) return jniEmptyBytes(env);
    if (key < GHOSTTY_KEY_UNIDENTIFIED || key > GHOSTTY_KEY_PASTE) return jniEmptyBytes(env);

    // For printable characters the text lets the legacy encoding emit raw text
    // when the remote side doesn't speak the Kitty keyboard protocol.
    size_t utf8_len = 0;
    char *utf8 = jstringToUtf8(env, utf8_jstring, &utf8_len);
    if (utf8 && utf8_len > 256) utf8_len = 0;

    GhosttyKeyEvent event = term->key_event;
    ghostty_key_event_set_action(event, (GhosttyKeyAction)action);
    ghostty_key_event_set_key(event, (GhosttyKey)key);
    ghostty_key_event_set_mods(event, (GhosttyMods)mods);
    ghostty_key_event_set_consumed_mods(event, 0);
    ghostty_key_event_set_composing(event, false);
    ghostty_key_event_set_unshifted_codepoint(event, codepoint > 0 ? (uint32_t)codepoint : 0);
    ghostty_key_event_set_utf8(event,
                               (GhosttyString){.ptr = (const uint8_t *)(utf8 ? utf8 : ""), .len = utf8 ? utf8_len : 0});

    ghostty_key_encoder_set_from_terminal(term->key_encoder, term->terminal);
    uint8_t buf[128];
    size_t written = 0;
    GhosttyResult result = ghostty_key_encoder_encode(term->key_encoder, event, buf, sizeof(buf), &written);
    ghostty_key_event_set_utf8(event, (GhosttyString){.ptr = (const uint8_t *)"", .len = 0});
    free(utf8);
    if (result != GHOSTTY_SUCCESS) return jniEmptyBytes(env);
    return jniBytes(env, buf, written);
}

static jbyteArray nativeEncodePaste(JNIEnv *env, jobject thiz, jlong handle, jstring data_jstring) {
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term || !data_jstring) return jniEmptyBytes(env);

    // Encoding mutates the data in place (stripping unsafe bytes and, for
    // non-bracketed pastes, converting newlines to \r), so it gets its own copy.
    size_t len = 0;
    char *data = jstringToUtf8(env, data_jstring, &len);
    if (!data) return jniEmptyBytes(env);
    if (len == 0) {
        free(data);
        return jniEmptyBytes(env);
    }

    bool bracketed = modeGet(term->terminal, GHOSTTY_MODE_BRACKETED_PASTE);
    size_t cap = len + 32;
    uint8_t *out = malloc(cap);
    size_t written = 0;
    GhosttyResult result = out ? ghostty_paste_encode(data, len, bracketed, out, cap, &written) : GHOSTTY_OUT_OF_MEMORY;
    if (result == GHOSTTY_OUT_OF_SPACE) {
        uint8_t *bigger = realloc(out, written);
        if (bigger) {
            out = bigger;
            cap = written;
            result = ghostty_paste_encode(data, len, bracketed, out, cap, &written);
        }
    }
    jbyteArray array = result == GHOSTTY_SUCCESS ? jniBytes(env, out, written) : jniEmptyBytes(env);
    free(out);
    free(data);
    return array;
}

static void nativeSetMouseEncodingSize(JNIEnv *env, jobject thiz, jlong handle, jint screen_width,
                                                       jint screen_height, jint cell_width, jint cell_height,
                                                       jint padding_top, jint padding_bottom, jint padding_left,
                                                       jint padding_right) {
    (void)env;
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term) return;
    GhosttyMouseEncoderSize size = GHOSTTY_INIT_SIZED(GhosttyMouseEncoderSize);
    size.screen_width = (uint32_t)boundedOr(screen_width, 1, MAX_SCREEN_PIXELS, 1);
    size.screen_height = (uint32_t)boundedOr(screen_height, 1, MAX_SCREEN_PIXELS, 1);
    size.cell_width = (uint32_t)boundedOr(cell_width, 1, MAX_CELL_PIXELS, 1);
    size.cell_height = (uint32_t)boundedOr(cell_height, 1, MAX_CELL_PIXELS, 1);
    size.padding_top = (uint32_t)boundedOr(padding_top, 0, MAX_SCREEN_PIXELS, 0);
    size.padding_bottom = (uint32_t)boundedOr(padding_bottom, 0, MAX_SCREEN_PIXELS, 0);
    size.padding_left = (uint32_t)boundedOr(padding_left, 0, MAX_SCREEN_PIXELS, 0);
    size.padding_right = (uint32_t)boundedOr(padding_right, 0, MAX_SCREEN_PIXELS, 0);
    ghostty_mouse_encoder_set(term->mouse_encoder, GHOSTTY_MOUSE_ENCODER_OPT_SIZE, &size);
}

static jbyteArray nativeDrainPtyWrites(JNIEnv *env, jobject thiz, jlong handle) {
    (void)thiz;
    Terminal *term = fromHandle(handle);
    if (!term || term->pty_writes.len == 0) return jniEmptyBytes(env);
    jbyteArray out = jniBytes(env, term->pty_writes.data, term->pty_writes.len);
    term->pty_writes.len = 0;
    return out;
}

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)reserved;
    JNIEnv *env = NULL;
    if ((*vm)->GetEnv(vm, (void **)&env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass bridge = (*env)->FindClass(env, "dev/hridaya/kubenexus/core/terminal/GhosttyBridge");
    if (!bridge) return JNI_ERR;
    static const JNINativeMethod methods[] = {
        {"nativeCreate", "(III)J", (void *)nativeCreate},
        {"nativeDestroy", "(J)V", (void *)nativeDestroy},
        {"nativeWriteRemote", "(J[B)V", (void *)nativeWriteRemote},
        {"nativeResize", "(JIIII)V", (void *)nativeResize},
        {"nativeScroll", "(JIFF)V", (void *)nativeScroll},
        {"nativeSnapshot", "(J)Ljava/nio/ByteBuffer;", (void *)nativeSnapshot},
        {"nativeEncodeKey", "(JIIIILjava/lang/String;)[B", (void *)nativeEncodeKey},
        {"nativeEncodePaste", "(JLjava/lang/String;)[B", (void *)nativeEncodePaste},
        {"nativeSetMouseEncodingSize", "(JIIIIIIII)V", (void *)nativeSetMouseEncodingSize},
        {"nativeDrainPtyWrites", "(J)[B", (void *)nativeDrainPtyWrites},
    };
    if ((*env)->RegisterNatives(env, bridge, methods, sizeof(methods) / sizeof(methods[0])) != JNI_OK) return JNI_ERR;
    return JNI_VERSION_1_6;
}

// Bionic has neither of these, which Ghostty's shared memory images need to link.
int shm_open(const char *name, int oflag, unsigned int mode) {
    (void)name;
    (void)oflag;
    (void)mode;
    return -1;
}

int shm_unlink(const char *name) {
    (void)name;
    return -1;
}
