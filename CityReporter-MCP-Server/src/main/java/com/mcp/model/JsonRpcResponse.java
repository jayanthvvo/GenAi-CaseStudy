package com.mcp.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.HashMap;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class JsonRpcResponse {

    private String jsonrpc = "2.0";
    private Object id;
    private Object result;
    private Map<String, Object> error;

    public JsonRpcResponse() {}

    public JsonRpcResponse(Object id, Object result) {
        this.jsonrpc = "2.0";
        this.id = id;
        this.result = result;
    }

    public static JsonRpcResponse success(Object id, Object result) {
        return new JsonRpcResponse(id, result);
    }

    public static JsonRpcResponse error(Object id, int code, String message) {
        JsonRpcResponse resp = new JsonRpcResponse();
        resp.setId(id);
        Map<String, Object> err = new HashMap<>();
        err.put("code", code);
        err.put("message", message);
        resp.setError(err);
        return resp;
    }

    public String getJsonrpc() {
        return jsonrpc;
    }

    public void setJsonrpc(String jsonrpc) {
        this.jsonrpc = jsonrpc;
    }

    public Object getId() {
        return id;
    }

    public void setId(Object id) {
        this.id = id;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }

    public Map<String, Object> getError() {
        return error;
    }

    public void setError(Map<String, Object> error) {
        this.error = error;
    }
}
