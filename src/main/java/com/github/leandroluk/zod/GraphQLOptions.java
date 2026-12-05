package com.github.leandroluk.zod;

/**
 * Configuration options for GraphQL SDL generation via {@link Z#toGraphQLSDL}.
 *
 * @param inputTypes emit {@code input} definitions instead of {@code type} definitions
 */
// @spec REQ-GQL-001
public record GraphQLOptions(boolean inputTypes) {
    public static final GraphQLOptions DEFAULT = new GraphQLOptions(false);

    public static GraphQLOptions defaults() {
        return DEFAULT;
    }

    public static GraphQLOptions input() {
        return new GraphQLOptions(true);
    }
}
