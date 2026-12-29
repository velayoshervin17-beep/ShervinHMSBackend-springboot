package com.shervin_hms_project.hms.audit.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Lightweight audit metadata for simple method executions.
 *
 * <p>Use explicit {@code AuditService.log()} calls for complex events that need before/after
 * values or business-specific context.</p>
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    String module();

    String action();

    String description() default "";

    String entityType() default "";

    /** SpEL expression, for example {@code "#id"} or {@code "#request.patientId"}. */
    String entityId() default "";
}
