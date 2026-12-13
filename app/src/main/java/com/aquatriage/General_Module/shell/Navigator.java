package com.aquatriage.General_Module.shell;

/** Implemented by the main screen so fragments can switch to another module. */
public interface Navigator {
    void navigateTo(String moduleId);
}
