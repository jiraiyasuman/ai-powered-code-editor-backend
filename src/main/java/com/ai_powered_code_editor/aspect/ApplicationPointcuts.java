package com.ai_powered_code_editor.aspect;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;

/** Shared pointcuts; not a Spring bean and does not execute advice itself. */
@Aspect
public class ApplicationPointcuts {

    @Pointcut("execution(public * *(..)) && within(com.ai_powered_code_editor.controller..*)"
            + " && @within(org.springframework.web.bind.annotation.RestController)")
    public void controllers() { }

    @Pointcut("execution(public * *(..)) && within(com.ai_powered_code_editor.service.impl..*)")
    public void services() { }

    // Includes inherited Spring Data CRUD methods on application repository beans.
    @Pointcut("bean(*Repository) && execution(public * org.springframework.data.repository.Repository+.*(..))")
    public void repositories() { }
}
