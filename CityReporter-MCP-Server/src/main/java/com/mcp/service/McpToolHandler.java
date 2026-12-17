package com.mcp.service;

import com.mcp.model.McpTool;
import com.mcp.model.McpToolResult;

import java.util.Map;

public interface McpToolHandler {
    McpTool getDefinition();
    McpToolResult execute(Map<String, Object> arguments);
}
