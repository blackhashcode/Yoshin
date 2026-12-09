package com.yoshin.common.config;

import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.converter.ResolvedSchema;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Schema;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springdoc.core.customizers.GlobalOpenApiCustomizer;
import org.springdoc.core.customizers.GlobalOperationCustomizer;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;

/**
 * Keeps response schemas when a controller documents a success response with {@code @Content(examples = ...)}.
 *
 * <p>springdoc drops the inferred schema as soon as {@code @ApiResponse} declares content, which leaves only the
 * example in the spec and breaks generated client types ({@code npm run gen:api}). This fills the missing schema
 * of every 2xx response from the handler's return type (unwrapping {@code ResponseEntity}) and registers the
 * schemas it references.
 */
@Component
class ResponseSchemaCustomizer implements GlobalOperationCustomizer, GlobalOpenApiCustomizer {

    @SuppressWarnings("rawtypes")
    private final Map<String, Schema> referenced = new ConcurrentHashMap<>();

    @Override
    public Operation customize(Operation operation, HandlerMethod handlerMethod) {
        if (operation.getResponses() == null) {
            return operation;
        }
        Type type = bodyType(handlerMethod.getReturnType().getGenericParameterType());
        if (type == null) {
            return operation;
        }
        ResolvedSchema[] resolved = new ResolvedSchema[1];
        operation.getResponses().forEach((code, response) -> {
            if (!code.startsWith("2") || response.getContent() == null) {
                return;
            }
            response.getContent().values().stream()
                    .filter(media -> media.getSchema() == null)
                    .forEach(media -> {
                        if (resolved[0] == null) {
                            resolved[0] = ModelConverters.getInstance(true)
                                    .resolveAsResolvedSchema(new AnnotatedType(type).resolveAsRef(true));
                            if (resolved[0].referencedSchemas != null) {
                                referenced.putAll(resolved[0].referencedSchemas);
                            }
                        }
                        media.setSchema(resolved[0].schema);
                    });
        });
        return operation;
    }

    @Override
    public void customise(OpenAPI openApi) {
        if (referenced.isEmpty()) {
            return;
        }
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        referenced.forEach((name, schema) -> {
            if (openApi.getComponents().getSchemas() == null
                    || !openApi.getComponents().getSchemas().containsKey(name)) {
                openApi.getComponents().addSchemas(name, schema);
            }
        });
    }

    /** The response body type, or null when there is none. */
    private static Type bodyType(Type returnType) {
        Type type = returnType;
        if (type instanceof ParameterizedType p && p.getRawType() == ResponseEntity.class) {
            type = p.getActualTypeArguments()[0];
        }
        if (type == void.class || type == Void.class || type == ResponseEntity.class) {
            return null;
        }
        return type;
    }
}
