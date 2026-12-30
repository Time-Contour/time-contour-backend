package com.timecontour.projects.api;

public enum Role {
    PROJECT_MANAGER, FOREMAN, BRIGADIER, WORKER, DEPARTMENT_HEAD, DEPARTMENT_MEMBER;

    /**
     * Определяет роль непосредственного руководителя участника проекта.
     */
    public Role supervisor() {
        return switch (this) {
            case PROJECT_MANAGER -> null;
            case FOREMAN, DEPARTMENT_HEAD -> PROJECT_MANAGER;
            case BRIGADIER -> FOREMAN;
            case WORKER -> BRIGADIER;
            case DEPARTMENT_MEMBER -> DEPARTMENT_HEAD;
        };
    }

    /**
     * Определяет, относится ли проектная роль к иерархии строительного подразделения.
     */
    public boolean construction() {
        return this == FOREMAN || this == BRIGADIER || this == WORKER;
    }
}
