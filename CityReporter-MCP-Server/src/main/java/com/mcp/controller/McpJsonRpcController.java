package com.mcp.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcp.model.*;
import com.mcp.service.ResourceRegistry;
import com.mcp.service.ToolRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
public class McpJsonRpcController {

    private static final Logger log = LoggerFactory.getLogger(McpJsonRpcController.class);

    private final ToolRegistry toolRegistry;
    private final ResourceRegistry resourceRegistry;
    private final ObjectMapper objectMapper;

    // Track active SSE client sessions
    private final Map<String, SseEmitter> activeSseSessions = new ConcurrentHashMap<>();

    public McpJsonRpcController(ToolRegistry toolRegistry, ResourceRegistry resourceRegistry, ObjectMapper objectMapper) {
        this.toolRegistry = toolRegistry;
        this.resourceRegistry = resourceRegistry;
        this.objectMapper = objectMapper;
    }

    /**
     * Standard MCP JSON-RPC 2.0 Endpoint
     */
    @PostMapping(value = {"/mcp", "/mcp/message"}, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonRpcResponse> handleJsonRpc(@RequestBody JsonRpcRequest request) {
        if (request == null || request.getMethod() == null) {
            return ResponseEntity.badRequest().body(JsonRpcResponse.error(null, -32600, "Invalid Request: missing method"));
        }

        String method = request.getMethod();
        Object id = request.getId();
        Map<String, Object> params = request.getParams() != null ? request.getParams() : Collections.emptyMap();

        log.debug("MCP JSON-RPC method '{}' received (id: {})", method, id);

        switch (method) {
            case "initialize": {
                Map<String, Object> serverInfo = Map.of(
                        "name", "CityReporter-MCP-Server",
                        "version", "1.0.0"
                );
                Map<String, Object> capabilities = Map.of(
                        "tools", Map.of("listChanged", true),
                        "resources", Map.of("subscribe", false, "listChanged", true),
                        "prompts", Map.of("listChanged", false)
                );
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("protocolVersion", "2024-11-05");
                result.put("capabilities", capabilities);
                result.put("serverInfo", serverInfo);
                return ResponseEntity.ok(JsonRpcResponse.success(id, result));
            }

            case "notifications/initialized": {
                log.info("Client acknowledged MCP initialization.");
                return ResponseEntity.ok(JsonRpcResponse.success(id, Map.of("status", "initialized")));
            }

            case "ping": {
                return ResponseEntity.ok(JsonRpcResponse.success(id, Collections.emptyMap()));
            }

            case "tools/list": {
                List<McpTool> tools = toolRegistry.listTools();
                return ResponseEntity.ok(JsonRpcResponse.success(id, Map.of("tools", tools)));
            }

            case "tools/call": {
                Object nameObj = params.get("name");
                if (!(nameObj instanceof String toolName) || toolName.isBlank()) {
                    return ResponseEntity.ok(JsonRpcResponse.error(id, -32602, "Invalid or missing string parameter 'name' for tools/call"));
                }
                Object rawArgs = params.get("arguments");
                if (rawArgs != null && !(rawArgs instanceof Map)) {
                    return ResponseEntity.ok(JsonRpcResponse.error(id, -32602, "Parameter 'arguments' must be a JSON object"));
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> arguments = rawArgs != null ? (Map<String, Object>) rawArgs : Collections.emptyMap();

                McpToolResult toolResult = toolRegistry.callTool(toolName, arguments);
                return ResponseEntity.ok(JsonRpcResponse.success(id, toolResult));
            }

            case "resources/list": {
                List<McpResource> resources = resourceRegistry.listResources();
                return ResponseEntity.ok(JsonRpcResponse.success(id, Map.of("resources", resources)));
            }

            case "resources/read": {
                Object uriObj = params.get("uri");
                if (!(uriObj instanceof String uri) || uri.isBlank()) {
                    return ResponseEntity.ok(JsonRpcResponse.error(id, -32602, "Invalid or missing string parameter 'uri' for resources/read"));
                }
                McpResource res = resourceRegistry.getResource(uri);
                if (res == null) {
                    return ResponseEntity.ok(JsonRpcResponse.error(id, -32002, "Resource not found: " + uri));
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("uri", res.getUri());
                item.put("mimeType", res.getMimeType());
                item.put("text", res.getText());
                return ResponseEntity.ok(JsonRpcResponse.success(id, Map.of("contents", List.of(item))));
            }

            default:
                log.warn("Unknown MCP JSON-RPC method requested: '{}'", method);
                return ResponseEntity.ok(JsonRpcResponse.error(id, -32601, "Method not found: " + method));
        }
    }

    /**
     * MCP SSE Transport Handshake Endpoint
     */
    @GetMapping(value = "/mcp/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connectSse() {
        String sessionId = UUID.randomUUID().toString();
        SseEmitter emitter = new SseEmitter(600_000L); // 10 minutes timeout

        activeSseSessions.put(sessionId, emitter);
        emitter.onCompletion(() -> activeSseSessions.remove(sessionId));
        emitter.onTimeout(() -> activeSseSessions.remove(sessionId));
        emitter.onError((e) -> activeSseSessions.remove(sessionId));

        try {
            // Standard MCP SSE handshake: send endpoint URI where messages must be POSTed
            String endpointUrl = "/mcp/message?sessionId=" + sessionId;
            emitter.send(SseEmitter.event().name("endpoint").data(endpointUrl));
            log.info("Client connected to MCP SSE stream with sessionId: {}", sessionId);
        } catch (IOException e) {
            log.warn("Failed to send initial SSE endpoint event: {}", e.getMessage());
        }

        return emitter;
    }
}
