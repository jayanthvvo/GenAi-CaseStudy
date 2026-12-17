package com.mcp.controller;

import com.mcp.model.McpResource;
import com.mcp.model.McpTool;
import com.mcp.model.McpToolResult;
import com.mcp.service.ResourceRegistry;
import com.mcp.service.ToolRegistry;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/mcp")
public class McpRestApiController {

    private final ToolRegistry toolRegistry;
    private final ResourceRegistry resourceRegistry;

    public McpRestApiController(ToolRegistry toolRegistry, ResourceRegistry resourceRegistry) {
        this.toolRegistry = toolRegistry;
        this.resourceRegistry = resourceRegistry;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "UP");
        status.put("service", "CityReporter-MCP-Server");
        status.put("port", 8085);
        status.put("toolsRegistered", toolRegistry.listTools().size());
        status.put("resourcesRegistered", resourceRegistry.listResources().size());
        return ResponseEntity.ok(status);
    }

    @GetMapping("/tools")
    public ResponseEntity<Map<String, Object>> listTools() {
        List<McpTool> tools = toolRegistry.listTools();
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("count", tools.size());
        resp.put("tools", tools);
        return ResponseEntity.ok(resp);
    }

    @GetMapping("/tools/{toolName}")
    public ResponseEntity<?> getTool(@PathVariable String toolName) {
        McpTool tool = toolRegistry.getToolDefinition(toolName);
        if (tool == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(tool);
    }

    @PostMapping("/tools/{toolName}/call")
    public ResponseEntity<McpToolResult> callTool(
            @PathVariable String toolName,
            @RequestBody(required = false) Map<String, Object> arguments) {
        if (!toolRegistry.hasTool(toolName)) {
            return ResponseEntity.status(404).body(McpToolResult.error("Unknown tool: " + toolName));
        }
        McpToolResult result = toolRegistry.callTool(toolName, arguments != null ? arguments : Collections.emptyMap());
        return ResponseEntity.ok(result);
    }

    @GetMapping("/resources")
    public ResponseEntity<List<McpResource>> listResources() {
        return ResponseEntity.ok(resourceRegistry.listResources());
    }

    @GetMapping("/resources/read")
    public ResponseEntity<?> readResource(@RequestParam String uri) {
        McpResource res = resourceRegistry.getResource(uri);
        if (res == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(res);
    }
}
