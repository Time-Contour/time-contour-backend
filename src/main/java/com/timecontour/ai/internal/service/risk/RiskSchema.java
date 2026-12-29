package com.timecontour.ai.internal.service.risk;

import com.networknt.schema.*;
import java.util.Map;

public final class RiskSchema {
    private static final String ID="https://time-contour.local/risks.json";
    public static final String DEFINITION="""
            {
             "type": "object",
             "additionalProperties": false,
             "required": [
              "risks"
             ],
             "properties": {
              "risks": {
               "type": "array",
               "minItems": 0,
               "maxItems": 16,
               "items": {
                "type": "object",
                "additionalProperties": false,
                "required": [
                 "category",
                 "causeTaskIds",
                 "affectedTaskIds",
                 "severity",
                 "title",
                 "description",
                 "evidence",
                 "potentialConsequences",
                 "recommendations"
                ],
                "properties": {
                 "category": {
                  "type": "string",
                  "pattern": "^[A-Z_]{1,40}$"
                 },
                 "causeTaskIds": {
                  "type": "array",
                  "minItems": 1,
                  "maxItems": 16,
                  "items": {
                   "type": "string",
                   "minLength": 1,
                   "maxLength": 36,
                   "pattern": ".*\\\\S.*"
                  },
                  "uniqueItems": true
                 },
                 "affectedTaskIds": {
                  "type": "array",
                  "minItems": 1,
                  "maxItems": 16,
                  "items": {
                   "type": "string",
                   "minLength": 1,
                   "maxLength": 36,
                   "pattern": ".*\\\\S.*"
                  },
                  "uniqueItems": true
                 },
                 "severity": {
                  "type": "string",
                  "enum": [
                   "LOW",
                   "MEDIUM",
                   "HIGH",
                   "CRITICAL"
                  ]
                 },
                 "title": {
                  "type": "string",
                  "minLength": 1,
                  "maxLength": 220,
                  "pattern": ".*\\\\S.*"
                 },
                 "description": {
                  "type": "string",
                  "minLength": 1,
                  "maxLength": 1500,
                  "pattern": ".*\\\\S.*"
                 },
                 "evidence": {
                  "type": "array",
                  "minItems": 1,
                  "maxItems": 16,
                  "items": {
                   "type": "string",
                   "minLength": 1,
                   "maxLength": 500,
                   "pattern": ".*\\\\S.*"
                  },
                  "uniqueItems": true
                 },
                 "potentialConsequences": {
                  "type": "string",
                  "minLength": 1,
                  "maxLength": 1000,
                  "pattern": ".*\\\\S.*"
                 },
                 "recommendations": {
                  "type": "array",
                  "minItems": 1,
                  "maxItems": 16,
                  "items": {
                   "type": "object",
                   "additionalProperties": false,
                   "required": [
                    "title",
                    "responsibleRole"
                   ],
                   "properties": {
                    "title": {
                     "type": "string",
                     "minLength": 1,
                     "maxLength": 300,
                     "pattern": ".*\\\\S.*"
                    },
                    "responsibleRole": {
                     "type": "string",
                     "enum": [
                      "PROJECT_MANAGER",
                      "FOREMAN",
                      "BRIGADIER",
                      "WORKER",
                      "DEPARTMENT_HEAD",
                      "DEPARTMENT_MEMBER"
                     ]
                    }
                   }
                  },
                  "uniqueItems": true
                 }
                }
               },
               "uniqueItems": true
              }
             }
            }
            """;
    private static final Schema SCHEMA=SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
            builder -> builder.schemas(Map.of(ID,DEFINITION))).getSchema(SchemaLocation.of(ID));

    public static void validate(String content) {
        if (content==null || content.length()>64000 || !SCHEMA.validate(content,InputFormat.JSON).isEmpty()) {
            throw new IllegalStateException("Ответ не соответствует схеме рисков");
        }
    }
}
