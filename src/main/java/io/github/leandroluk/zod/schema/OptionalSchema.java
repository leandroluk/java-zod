package io.github.leandroluk.zod.schema;

import io.github.leandroluk.zod.AnySchema;
import io.github.leandroluk.zod.BaseSchema;
import io.github.leandroluk.zod.IssueCode;
import io.github.leandroluk.zod.Meta;
import io.github.leandroluk.zod.MetaBuilder;
import io.github.leandroluk.zod.Schema;
import io.github.leandroluk.zod.ZodIssue;
import io.github.leandroluk.zod.internal.Absent;
import io.github.leandroluk.zod.internal.AbsentHandler;
import io.github.leandroluk.zod.internal.ErrorOverride;
import io.github.leandroluk.zod.internal.InternalSchemaAccess;
import io.github.leandroluk.zod.internal.Node;
import io.github.leandroluk.zod.internal.NodeKind;
import io.github.leandroluk.zod.internal.ParseContext;
import io.github.leandroluk.zod.internal.UnwrappingNode;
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
