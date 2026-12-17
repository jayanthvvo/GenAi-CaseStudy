package com.mcp.service;

import com.mcp.model.McpTool;
import com.mcp.model.McpToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(ToolRegistry.class);

    private final Map<String, McpToolHandler> tools = new ConcurrentHashMap<>();

    public ToolRegistry() {
    }

    public ToolRegistry(List<McpToolHandler> handlers) {
        if (handlers != null) {
            for (McpToolHandler handler : handlers) {
                registerTool(handler);
            }
        }
    }

    public void registerTool(McpToolHandler handler) {
        if (handler != null && handler.getDefinition() != null) {
            String name = handler.getDefinition().getName();
            tools.put(name, handler);
            log.info("Registered MCP tool: '{}' - {}", name, handler.getDefinition().getDescription());
        }
    }

    public List<McpTool> listTools() {
        List<McpTool> list = new ArrayList<>();
        for (McpToolHandler handler : tools.values()) {
            list.add(handler.getDefinition());
        }
        list.sort(Comparator.comparing(McpTool::getName));
        return list;
    }

    public boolean hasTool(String name) {
        return tools.containsKey(name);
    }

    public McpTool getToolDefinition(String name) {
        McpToolHandler handler = tools.get(name);
        return handler != null ? handler.getDefinition() : null;
    }

    public McpToolResult callTool(String name, Map<String, Object> arguments) {
        McpToolHandler handler = tools.get(name);
        if (handler == null) {
            log.warn("Attempted to call unregistered MCP tool: '{}'", name);
            return McpToolResult.error("Unknown tool: " + name + ". Available tools: " + tools.keySet());
        }

        Map<String, Object> safeArgs = arguments != null ? arguments : Collections.emptyMap();
        String missingParamError = validateRequiredParams(handler.getDefinition(), safeArgs);
        if (missingParamError != null) {
            return McpToolResult.error(missingParamError);
        }

        try {
            log.info("Invoking MCP tool: '{}'", name);
            return handler.execute(safeArgs);
        } catch (Exception e) {
            log.error("Execution error in tool '{}': {}", name, e.getMessage(), e);
            return McpToolResult.error("Error executing tool '" + name + "': " + e.getMessage());
        }
    }

    private String validateRequiredParams(McpTool definition, Map<String, Object> args) {
        if (definition == null || definition.getInputSchema() == null) {
            return null;
        }
        Object reqObj = definition.getInputSchema().get("required");
        if (!(reqObj instanceof List<?> requiredList)) {
            return null;
        }
        for (Object reqFieldObj : requiredList) {
            if (reqFieldObj instanceof String reqField) {
                Object val = args.get(reqField);
                if (val == null || (val instanceof String s && s.isBlank())) {
                    return "Missing required parameter '" + reqField + "' for tool '" + definition.getName() + "'";
                }
            }
        }
        return null;
    }
}
