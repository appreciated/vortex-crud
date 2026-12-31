package com.github.appreciated.vortex_forge.api.graphql;

import graphql.GraphQLContext;
import graphql.execution.CoercedVariables;
import graphql.language.FloatValue;
import graphql.language.IntValue;
import graphql.language.StringValue;
import graphql.language.Value;
import graphql.schema.Coercing;
import graphql.schema.CoercingParseLiteralException;
import graphql.schema.CoercingParseValueException;
import graphql.schema.CoercingSerializeException;
import graphql.schema.GraphQLScalarType;

import java.math.BigDecimal;
import java.util.Locale;

/** Keeps exact amounts, which GraphQL's own Float would round. */
final class DecimalScalar implements Coercing<BigDecimal, BigDecimal> {

    static final GraphQLScalarType TYPE = GraphQLScalarType.newScalar()
            .name("Decimal")
            .description("A decimal number of any precision")
            .coercing(new DecimalScalar())
            .build();

    private DecimalScalar() {
    }

    @Override
    public BigDecimal serialize(Object value, GraphQLContext context, Locale locale) {
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            throw new CoercingSerializeException("Not a decimal number", e);
        }
    }

    @Override
    public BigDecimal parseValue(Object value, GraphQLContext context, Locale locale) {
        try {
            return new BigDecimal(value.toString());
        } catch (NumberFormatException e) {
            throw new CoercingParseValueException("Not a decimal number", e);
        }
    }

    @Override
    public BigDecimal parseLiteral(Value<?> value, CoercedVariables variables, GraphQLContext context, Locale locale) {
        return switch (value) {
            case IntValue number -> new BigDecimal(number.getValue());
            case FloatValue number -> number.getValue();
            case StringValue text -> parseText(text.getValue());
            default -> throw new CoercingParseLiteralException("Not a decimal number");
        };
    }

    private BigDecimal parseText(String text) {
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException e) {
            throw new CoercingParseLiteralException("Not a decimal number", e);
        }
    }
}
