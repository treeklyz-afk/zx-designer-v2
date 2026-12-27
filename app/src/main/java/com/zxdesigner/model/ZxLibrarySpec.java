package com.zxdesigner.model;

import java.io.Serializable;
import java.util.UUID;

public class ZxLibrarySpec implements Serializable {
    public static final String TYPE_AAR = "AAR";
    public static final String TYPE_JAR = "JAR";
    public static final String TYPE_SO = "SO";
    public static final String TYPE_MAVEN = "MAVEN";

    public String id = UUID.randomUUID().toString();
    public String name = "";
    public String type = TYPE_MAVEN;
    public String version = "1.0.0";
    public String coordinate = ""; // e.g. com.squareup.okhttp3:okhttp:4.12.0
    public String filePath = "";
    public String abi = "universal"; // universal, arm64-v8a, armeabi-v7a, x86_64
    public boolean enabled = true;
    public boolean compatible = true;
    public String validationMessage = "Validated";
    public long addedAt = System.currentTimeMillis();
}
