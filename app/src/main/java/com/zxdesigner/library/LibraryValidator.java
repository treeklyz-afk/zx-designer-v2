package com.zxdesigner.library;

import com.zxdesigner.model.ZxLibrarySpec;

/**
 * Validates imported AAR, JAR, SO, and Maven dependencies for syntax and ABI compatibility.
 * Treats all third-party libraries as untrusted until validated.
 */
public final class LibraryValidator {
    private LibraryValidator() {}

    public static void validate(ZxLibrarySpec lib) {
        if (lib == null) return;
        if (ZxLibrarySpec.TYPE_MAVEN.equals(lib.type)) {
            String coord = lib.coordinate == null ? "" : lib.coordinate.trim();
            String[] parts = coord.split(":");
            if (parts.length == 3 && !parts[0].isEmpty() && !parts[1].isEmpty() && !parts[2].isEmpty()) {
                lib.compatible = true;
                lib.version = parts[2];
                if (lib.name == null || lib.name.isEmpty()) lib.name = parts[1];
                lib.validationMessage = "Valid Maven coordinate (verify trusted publisher before build)";
            } else {
                lib.compatible = false;
                lib.validationMessage = "Invalid coordinate. Use group:artifact:version";
            }
        } else if (ZxLibrarySpec.TYPE_SO.equals(lib.type)) {
            boolean okAbi = "arm64-v8a".equals(lib.abi) || "armeabi-v7a".equals(lib.abi) || "x86_64".equals(lib.abi);
            lib.compatible = okAbi;
            lib.validationMessage = okAbi
                    ? "Native ABI " + lib.abi + " valid (untrusted binary — verify source)"
                    : "Unsupported ABI: " + lib.abi;
        } else {
            // AAR / JAR
            boolean hasExt = lib.name != null &&
                    (lib.name.toLowerCase().endsWith(".aar") || lib.name.toLowerCase().endsWith(".jar"));
            lib.compatible = hasExt || (lib.filePath != null && !lib.filePath.isEmpty());
            lib.validationMessage = lib.compatible
                    ? lib.type + " ready for build inclusion (review untrusted code)"
                    : "File must be a valid .aar or .jar archive.";
        }
    }
}
