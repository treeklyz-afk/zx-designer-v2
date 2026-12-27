package com.zxdesigner;

import android.app.Application;

import com.zxdesigner.builder.ToolchainManager;
import com.zxdesigner.data.AuthStore;
import com.zxdesigner.data.ProjectRepository;
import com.zxdesigner.firebase.ZxFirebaseManager;

public class ZxApplication extends Application {
    private static ZxApplication instance;
    private ProjectRepository projectRepository;
    private AuthStore authStore;
    private ToolchainManager toolchainManager;
    private ZxFirebaseManager firebaseManager;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        projectRepository = new ProjectRepository(this);
        authStore = new AuthStore(this);
        toolchainManager = new ToolchainManager(this);
        firebaseManager = new ZxFirebaseManager(this);
    }

    public static ZxApplication get() {
        return instance;
    }

    public ProjectRepository projects() {
        return projectRepository;
    }

    public AuthStore auth() {
        return authStore;
    }

    public ToolchainManager toolchain() {
        return toolchainManager;
    }

    public ZxFirebaseManager firebase() {
        return firebaseManager;
    }
}
