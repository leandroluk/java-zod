package com.github.leandroluk.zod.schema;

import com.github.leandroluk.zod.AnySchema;
import com.github.leandroluk.zod.BaseSchema;
import com.github.leandroluk.zod.IssueCode;
import com.github.leandroluk.zod.Meta;
import com.github.leandroluk.zod.MetaBuilder;
import com.github.leandroluk.zod.Schema;
import com.github.leandroluk.zod.ZodIssue;
import com.github.leandroluk.zod.internal.Absent;
import com.github.leandroluk.zod.internal.AbsentHandler;
import com.github.leandroluk.zod.internal.ErrorOverride;
import com.github.leandroluk.zod.internal.InternalSchemaAccess;
import com.github.leandroluk.zod.internal.Node;
import com.github.leandroluk.zod.internal.NodeKind;
import com.github.leandroluk.zod.internal.ParseContext;
import com.github.leandroluk.zod.internal.UnwrappingNode;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Wrapper schema allowing an object key to be absent ({@code null} is still rejected).
 *
 * @param <T> inner output type
 */
// @spec REQ-OBJ-003
public final class OptionalSchema<T> extends BaseSchema<T> {
    private final Schema<T> inner;

    public OptionalSchema(Schema<T> inner) {
        this(inner, Meta.EMPTY);
    }

    private OptionalSchema(Schema<T> inner, Meta meta) {
        super(new OptionalNode<>(Objects.requireNonNull(inner, "inner")), meta);
        this.inner = inner;
    }

    public Schema<T> unwrap() {
        return inner;
    }

    public OptionalSchema<T> meta(Consumer<MetaBuilder> configure) {
        return new OptionalSchema<>(inner, applyMeta(getMeta(), configure));
    }

    public OptionalSchema<T> error(String message) {
        return new OptionalSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofMessage(message)));
    }

    public OptionalSchema<T> errorFn(Function<ZodIssue, String> fn) {
        return new OptionalSchema<>(inner, getMeta().withErrorOverride(ErrorOverride.ofFunction(fn)));
    }

    private record OptionalNode<T>(Schema<T> inner) implements UnwrappingNode, AbsentHandler {
        @Override
        public Object parse(ParseContext ctx, Object input) {
            if (input == Absent.INSTANCE) {
                return null;
            }
            if (input == null) {
                ctx.addIssue(ZodIssue.builder(IssueCode.INVALID_TYPE)
                        .expected("non-null")
                        .input(null));
                return ParseContext.FAILED;
            }
            return InternalSchemaAccess.nodeOf(inner).parse(ctx, input);
        }

        @Override
        public Object parseAbsent(ParseContext ctx) {
            return null;
        }

        @Override
        public NodeKind kind() {
            return NodeKind.OPTIONAL;
        }

        @Override
        public AnySchema unwrap() {
            return inner;
        }
    }
}
