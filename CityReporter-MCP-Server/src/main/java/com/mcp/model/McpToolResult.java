package com.mcp.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.*;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class McpToolResult {

    private List<Map<String, Object>> content = new ArrayList<>();
    private boolean isError = false;

    public McpToolResult() {}

    public McpToolResult(List<Map<String, Object>> content, boolean isError) {
        this.content = content != null ? content : new ArrayList<>();
        this.isError = isError;
    }

    public List<Map<String, Object>> getContent() {
        return content;
    }

    public void setContent(List<Map<String, Object>> content) {
        this.content = content;
    }

    public boolean isIsError() {
        return isError;
    }

    public void setIsError(boolean isError) {
        this.isError = isError;
    }

    public static McpToolResult text(String text) {
        McpToolResult res = new McpToolResult();
        Map<String, Object> item = new HashMap<>();
        item.put("type", "text");
        item.put("text", text);
        res.getContent().add(item);
        res.setIsError(false);
        return res;
    }

    public static McpToolResult json(Object obj, ObjectMapper mapper) {
        try {
            String jsonStr = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
            return text(jsonStr);
        } catch (Exception e) {
            return text(String.valueOf(obj));
        }
    }

    public static McpToolResult error(String errorMessage) {
        McpToolResult res = new McpToolResult();
        Map<String, Object> item = new HashMap<>();
        item.put("type", "text");
        item.put("text", errorMessage);
        res.getContent().add(item);
        res.setIsError(true);
        return res;
    }
}
