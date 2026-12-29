package com.shervin_hms_project.hms.audit.aspect;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.audit.AuditStatus;
import com.shervin_hms_project.hms.audit.annotation.Audited;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/** Builds simple audit events from {@link Audited} metadata and method execution result. */
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    private final AuditService auditService;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    @Around("@annotation(audited)")
    public Object logAuditedMethod(ProceedingJoinPoint joinPoint, Audited audited) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        EvaluationContext context = evaluationContext(signature.getMethod(), joinPoint.getArgs());
        String description = resolveDescription(audited, context);
        Long entityId = resolveEntityId(audited.entityId(), context);

        Object result;
        try {
            result = joinPoint.proceed();
        } catch (Throwable ex) {
            try {
                auditService.log(AuditLogRequest.builder()
                        .module(audited.module())
                        .action(audited.action())
                        .entityType(audited.entityType())
                        .entityId(entityId)
                        .description(description + " failed: " + ex.getClass().getSimpleName())
                        .status(AuditStatus.FAILED)
                        .build());
            } catch (Exception auditEx) {
                log.warn("Could not write failed audit event for {}.{}", audited.module(), audited.action(), auditEx);
            }
            throw ex;
        }

        auditService.log(AuditLogRequest.builder()
                .module(audited.module())
                .action(audited.action())
                .entityType(audited.entityType())
                .entityId(entityId)
                .description(description)
                .status(AuditStatus.SUCCESS)
                .build());

        return result;
    }

    private EvaluationContext evaluationContext(Method method, Object[] args) {
        StandardEvaluationContext context = new StandardEvaluationContext();
        context.setVariable("args", args);

        String[] parameterNames = parameterNameDiscoverer.getParameterNames(method);
        for (int i = 0; i < args.length; i++) {
            context.setVariable("p" + i, args[i]);
            if (parameterNames != null && parameterNames[i] != null) {
                context.setVariable(parameterNames[i], args[i]);
            }
        }
        return context;
    }

    private String resolveDescription(Audited audited, EvaluationContext context) {
        if (audited.description() == null || audited.description().isBlank()) {
            return audited.action() + " executed in " + audited.module();
        }

        String description = audited.description();
        if (description.contains("#") || description.contains("T(")) {
            try {
                String evaluated = expressionParser.parseExpression(description).getValue(context, String.class);
                return evaluated == null ? description : evaluated;
            } catch (Exception ex) {
                log.warn("Could not evaluate audit description '{}'", description, ex);
            }
        }
        return description;
    }

    private Long resolveEntityId(String expression, EvaluationContext context) {
        if (expression == null || expression.isBlank()) {
            return null;
        }
        try {
            Object value = expressionParser.parseExpression(expression).getValue(context);
            if (value instanceof Number number) {
                return number.longValue();
            }
            if (value instanceof String string && !string.isBlank()) {
                return Long.parseLong(string.trim());
            }
        } catch (Exception ex) {
            log.warn("Could not evaluate audit entityId expression '{}'", expression, ex);
        }
        return null;
    }
}
