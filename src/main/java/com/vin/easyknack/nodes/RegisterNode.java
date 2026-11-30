package com.vin.easyknack.nodes;

import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface RegisterNode {
    String id();
    String title();
    NodeCategory category() default NodeCategory.EFFECT;
    /** Optional plugin-defined menu category; independent of the semantic node kind. */
    String categoryPath() default "";
    NodeKind kind();
    boolean experimental() default false;
}

