package com.shreemadhan.researchassistant.security;

import com.shreemadhan.researchassistant.exception.ApiException;
import org.springframework.stereotype.Component;

/**
 * Safety rule: "Prevent unauthorized destructive actions."
 *
 * - Every DELETE endpoint must receive the header  X-Confirm-Action: DELETE
 *   The React app only sends it after the user clicks OK in a confirmation dialog.
 * - The autonomous agent has NO delete tool at all (see ToolRegistry), so a research
 *   document can never trick the agent into deleting data.
 */
@Component
public class DestructiveActionGuard {

    public static final String HEADER = "X-Confirm-Action";
    public static final String EXPECTED = "DELETE";

    public void requireConfirmation(String headerValue, String what) {
        if (headerValue == null || !EXPECTED.equalsIgnoreCase(headerValue.trim())) {
            throw ApiException.forbidden("Deleting " + what + " requires explicit confirmation (header "
                    + HEADER + ": " + EXPECTED + ")");
        }
    }
}
