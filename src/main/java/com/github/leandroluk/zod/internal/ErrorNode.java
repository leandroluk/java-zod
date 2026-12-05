package com.github.leandroluk.zod.internal;

/**
 * Wraps a {@link Node} with a schema-level {@link ErrorOverride}.
 */
// @spec REQ-CORE-002
public final class ErrorNode implements Node {
    private final Node inner;
    private final ErrorOverride override;

    public ErrorNode(Node inner, ErrorOverride override) {
        this.inner = inner;
        this.override = override;
    }

    public Node inner() {
        return inner;
    }

    public ErrorOverride override() {
        return override;
    }

    @Override
    public Object parse(ParseContext ctx, Object input) {
        ErrorOverride prev = ctx.getSchemaError();
        int prevDepth = ctx.getSchemaErrorDepth();
        ctx.setSchemaError(override, ctx.pathLength());
        try {
            return inner.parse(ctx, input);
        } finally {
            ctx.setSchemaError(prev, prevDepth);
        }
    }

    @Override
    public NodeKind kind() {
        return inner.kind();
    }
}
