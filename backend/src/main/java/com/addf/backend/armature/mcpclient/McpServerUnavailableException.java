package com.addf.backend.armature.mcpclient;

import com.addf.backend.armature.problem.ProblemException;
import com.addf.backend.armature.problem.ProblemType;

/** {@code mcp-server-unavailable}: an MCP server did not answer, or did not answer as MCP. */
public class McpServerUnavailableException extends ProblemException {

    public McpServerUnavailableException(String detail) {
        super(ProblemType.MCP_SERVER_UNAVAILABLE, detail);
    }
}
