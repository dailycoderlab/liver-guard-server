package com.sky.liverguard.storage;

public interface AssetStorage {

    void putPng(String sha256, byte[] pngBytes);

    void deletePng(String sha256);

    String publicUrl(String sha256);
}
