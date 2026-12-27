package com.zxdesigner.model;

import java.io.Serializable;
import java.util.UUID;

public class ZxAssetSpec implements Serializable {
    public static final String TYPE_IMAGE = "IMAGE";
    public static final String TYPE_ICON = "ICON";
    public static final String TYPE_FONT = "FONT";
    public static final String TYPE_BACKGROUND = "BACKGROUND";

    public String id = UUID.randomUUID().toString();
    public String name = "asset";
    public String type = TYPE_IMAGE;
    public String filePath = "";
    public long sizeBytes = 0;
    public long addedAt = System.currentTimeMillis();

    public ZxAssetSpec() {}

    public ZxAssetSpec(String name, String type, String filePath, long sizeBytes) {
        this.name = name;
        this.type = type;
        this.filePath = filePath;
        this.sizeBytes = sizeBytes;
    }
}
