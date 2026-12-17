package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class VerifyResolutionRequest {

    @NotBlank(message = "Action is required")
    @Pattern(regexp = "^(CONFIRM|REOPEN)$", flags = Pattern.Flag.CASE_INSENSITIVE, message = "Action must be either CONFIRM or REOPEN")
    private String action;

    private String reason;

    private String reopenImageKey;

    public VerifyResolutionRequest() {}

    public VerifyResolutionRequest(String action, String reason, String reopenImageKey) {
        this.action = action;
        this.reason = reason;
        this.reopenImageKey = reopenImageKey;
    }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getReopenImageKey() { return reopenImageKey; }
    public void setReopenImageKey(String reopenImageKey) { this.reopenImageKey = reopenImageKey; }
}
