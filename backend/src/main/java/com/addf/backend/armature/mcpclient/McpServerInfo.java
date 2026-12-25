package com.addf.backend.armature.mcpclient;

/**
 * What an MCP server says about itself in its {@code initialize} answer.
 *
 * @param name {@code serverInfo.name}, the server's programmatic name
 * @param title {@code serverInfo.title}, its name for people, or {@code null}
 * @param version {@code serverInfo.version}, as the server writes it
 * @param instructions how to use the server, or {@code null}
 */
public record McpServerInfo(String name, String title, String version, String instructions) {
}
