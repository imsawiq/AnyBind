package org.sawiq.anybind.client.files;

import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLProperties;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileCallbackI;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;
import org.sawiq.anybind.Anybind;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;

/**
 * Native file pickers for Minecraft 26.3, which ships SDL instead of GLFW and no longer bundles
 * tiny file dialogs. SDL's dialogs are asynchronous: the game keeps running and the callback
 * completes the returned future, so the calling screen never blocks.
 */
public final class NativeFileDialogs {

    private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean();

    private NativeFileDialogs() {
    }

    public static CompletableFuture<Optional<Path>> chooseFile(
            String title,
            String currentPath,
            List<String> filterPatterns,
            String filterDescription
    ) {
        List<String> patterns = filterPatterns == null ? List.of() : List.copyOf(filterPatterns);
        return show(SDLDialog.SDL_FILEDIALOG_OPENFILE, title, currentPath, patterns, filterDescription);
    }

    public static CompletableFuture<Optional<Path>> chooseFolder(String title, String currentPath) {
        return show(SDLDialog.SDL_FILEDIALOG_OPENFOLDER, title, currentPath, List.of(), null);
    }

    private static CompletableFuture<Optional<Path>> show(
            int dialogType,
            String title,
            String currentPath,
            List<String> patterns,
            String filterDescription
    ) {
        if (!DIALOG_OPEN.compareAndSet(false, true)) {
            return CompletableFuture.completedFuture(Optional.empty());
        }

        DialogRequest request = new DialogRequest();
        try {
            request.show(dialogType, title, initialLocation(currentPath), patterns, filterDescription);
        } catch (RuntimeException | LinkageError failure) {
            Anybind.LOGGER.warn("AnyBind: native file dialog failed", failure);
            request.finish(Optional.empty());
        }
        return request.selection;
    }

    /**
     * One in-flight dialog. SDL reads the filter array while the dialog is open, so every native
     * allocation stays alive until the callback fires and is released from the client thread.
     */
    private static final class DialogRequest implements SDL_DialogFileCallbackI {

        private final CompletableFuture<Optional<Path>> selection = new CompletableFuture<>();
        private final List<ByteBuffer> nativeStrings = new ArrayList<>();

        private SDL_DialogFileFilter.Buffer filters;
        private SDL_DialogFileCallback callback;
        private int properties;

        private void show(
                int dialogType,
                String title,
                String location,
                List<String> patterns,
                String filterDescription
        ) {
            properties = SDLProperties.SDL_CreateProperties();
            if (properties == 0) {
                Anybind.LOGGER.warn("AnyBind: could not create SDL dialog properties");
                finish(Optional.empty());
                return;
            }

            if (title != null && !title.isBlank()) {
                SDLProperties.SDL_SetStringProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_TITLE_STRING, title);
            }
            SDLProperties.SDL_SetStringProperty(properties, SDLDialog.SDL_PROP_FILE_DIALOG_LOCATION_STRING, location);

            String filterPattern = sdlPattern(patterns);
            if (filterPattern != null) {
                filters = SDL_DialogFileFilter.malloc(1);
                filters.position(0)
                        .name(allocateString(filterDescription == null ? "Files" : filterDescription))
                        .pattern(allocateString(filterPattern));
                filters.position(0);
                SDLProperties.SDL_SetPointerProperty(
                        properties, SDLDialog.SDL_PROP_FILE_DIALOG_FILTERS_POINTER, filters.address());
                SDLProperties.SDL_SetNumberProperty(
                        properties, SDLDialog.SDL_PROP_FILE_DIALOG_NFILTERS_NUMBER, filters.remaining());
            }

            callback = SDL_DialogFileCallback.create(this);
            SDLDialog.SDL_ShowFileDialogWithProperties(dialogType, callback, MemoryUtil.NULL, properties);
        }

        @Override
        public void invoke(long userdata, long fileList, int filterIndex) {
            if (fileList == MemoryUtil.NULL) {
                Anybind.LOGGER.warn("AnyBind: native file dialog failed");
                finish(Optional.empty());
                return;
            }

            long firstFile = MemoryUtil.memGetAddress(fileList);
            if (firstFile == MemoryUtil.NULL) {
                finish(Optional.empty());
                return;
            }
            finish(normalize(MemoryUtil.memUTF8(firstFile)));
        }

        private void finish(Optional<Path> result) {
            selection.complete(result);
            DIALOG_OPEN.set(false);
            // The callback is still on the stack here, so release native memory from the game loop.
            Minecraft.getInstance().execute(this::releaseNativeResources);
        }

        private void releaseNativeResources() {
            if (properties != 0) {
                SDLProperties.SDL_DestroyProperties(properties);
                properties = 0;
            }
            if (callback != null) {
                callback.free();
                callback = null;
            }
            if (filters != null) {
                filters.free();
                filters = null;
            }
            nativeStrings.forEach(MemoryUtil::memFree);
            nativeStrings.clear();
        }

        private ByteBuffer allocateString(String text) {
            ByteBuffer encoded = MemoryUtil.memUTF8(text);
            nativeStrings.add(encoded);
            return encoded;
        }
    }

    /**
     * Converts tiny-file-dialog style patterns ({@code *.bat}) into SDL's format
     * ({@code bat;cmd}). Returns {@code null} when the dialog should not filter at all.
     */
    private static String sdlPattern(List<String> patterns) {
        List<String> extensions = new ArrayList<>();
        for (String pattern : patterns) {
            String extension = pattern == null ? "" : pattern.trim();
            if (extension.startsWith("*.")) {
                extension = extension.substring(2);
            }
            if (extension.isEmpty() || extension.equals("*") || extension.contains("*")) {
                return "*";
            }
            extensions.add(extension);
        }
        return extensions.isEmpty() ? null : String.join(";", extensions);
    }

    private static Optional<Path> normalize(String selectedPath) {
        if (selectedPath == null || selectedPath.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(selectedPath).toAbsolutePath().normalize());
        } catch (InvalidPathException exception) {
            Anybind.LOGGER.warn("AnyBind: file dialog returned an invalid path", exception);
            return Optional.empty();
        }
    }

    private static String initialLocation(String rawPath) {
        if (rawPath != null && !rawPath.isBlank()) {
            try {
                Path path = Path.of(rawPath.trim()).toAbsolutePath().normalize();
                if (Files.exists(path)) {
                    return path.toString();
                }
                Path parent = path.getParent();
                if (parent != null && Files.isDirectory(parent)) {
                    return parent.toString();
                }
            } catch (InvalidPathException ignored) {
                // Fall through to the user's home directory.
            }
        }
        return System.getProperty("user.home", ".");
    }
}
