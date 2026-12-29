package com.deeptrace.client.module;

public enum Category {
    ALL("Tất cả"), SEARCH("Tìm kiếm"), OBSERVE("Quan sát"), SURVIVAL("Sinh tồn");

    public final String title;

    Category(String title) {
        this.title = title;
    }
}
