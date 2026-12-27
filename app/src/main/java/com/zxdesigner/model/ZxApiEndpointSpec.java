package com.zxdesigner.model;

import java.io.Serializable;
import java.util.UUID;

public class ZxApiEndpointSpec implements Serializable {
    public String id = UUID.randomUUID().toString();
    public String name = "Get Items";
    public String method = "GET";
    public String path = "/api/v1/items";
    public String description = "";

    public ZxApiEndpointSpec() {}

    public ZxApiEndpointSpec(String name, String method, String path, String description) {
        this.name = name;
        this.method = method;
        this.path = path;
        this.description = description;
    }
}
