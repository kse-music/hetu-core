/*
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.prestosql.plugin.http;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import com.google.common.io.ByteSource;
import io.airlift.json.JsonCodec;
import io.airlift.slice.Slice;
import io.airlift.slice.Slices;
import io.prestosql.spi.connector.RecordCursor;
import io.prestosql.spi.type.Type;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.*;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkState;
import static io.prestosql.spi.type.BigintType.BIGINT;
import static io.prestosql.spi.type.BooleanType.BOOLEAN;
import static io.prestosql.spi.type.DoubleType.DOUBLE;
import static io.prestosql.spi.type.VarcharType.createUnboundedVarcharType;

public class HttpRecordCursor implements RecordCursor {

    private static final JsonCodec<List<Map<String, Object>>> CODEC =
            JsonCodec.listJsonCodec(JsonCodec.mapJsonCodec(String.class, Object.class));

    private final List<HttpColumnHandle> columnHandles;
    private final Map<Integer, String> fieldToColumnIndexMap;
    private final Iterator<Map<String, Object>> records;
    private final long totalBytes;
    private final long readTimeNanos;

    private Map<String, Object> data;

    public HttpRecordCursor(List<HttpColumnHandle> columnHandles, ByteSource byteSource) {
        this.columnHandles = columnHandles;
        fieldToColumnIndexMap = new HashMap<>(columnHandles.size());
        for (HttpColumnHandle columnHandle : columnHandles) {
            fieldToColumnIndexMap.put(columnHandle.getOrdinalPosition(), columnHandle.getColumnName());
        }
        try {
            long startTime = System.nanoTime();
            byte[] bytes = byteSource.read();
            totalBytes = bytes.length;
            List<Map<String, Object>> records = CODEC.fromJson(bytes);
            this.records = records.iterator();
            this.readTimeNanos = System.nanoTime() - startTime;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read byteSource", e);
        }
    }

    @Override
    public long getCompletedBytes() {
        return totalBytes;
    }

    @Override
    public long getReadTimeNanos() {
        return readTimeNanos;
    }

    @Override
    public Type getType(int field) {
        checkArgument(field < columnHandles.size(), "Invalid field index");
        return columnHandles.get(field).getColumnType();
    }

    @Override
    public boolean advanceNextPosition() {
        if (!records.hasNext()) {
            data = null;
            return false;
        }
        ImmutableMap.Builder<String, Object> builder = ImmutableMap.builder();
        records.next().forEach((k,v) -> builder.put(k.toLowerCase(Locale.ENGLISH), v));
        data = builder.build();
        return true;
    }

    private String getFieldValue(int field) {
        return data.get(getFieldName(field)).toString();
    }

    private String getFieldName(int field) {
        checkState(data != null, "Cursor has not been advanced yet");
        return fieldToColumnIndexMap.get(field);
    }

    @Override
    public boolean getBoolean(int field) {
        checkFieldType(field, BOOLEAN);
        return Boolean.parseBoolean(getFieldValue(field));
    }

    @Override
    public long getLong(int field) {
        checkFieldType(field, BIGINT);
        return Long.parseLong(getFieldValue(field));
    }

    @Override
    public double getDouble(int field) {
        checkFieldType(field, DOUBLE);
        return Double.parseDouble(getFieldValue(field));
    }

    @Override
    public Slice getSlice(int field) {
        checkFieldType(field, createUnboundedVarcharType());
        return Slices.utf8Slice(getFieldValue(field));
    }

    @Override
    public Object getObject(int field) {
        return data.get(getFieldName(field));
    }

    @Override
    public boolean isNull(int field) {
        checkArgument(field < columnHandles.size(), "Invalid field index");
        return Strings.isNullOrEmpty(getFieldValue(field));
    }

    private void checkFieldType(int field, Type expected) {
        Type actual = getType(field);
        checkArgument(actual.getJavaType().equals(expected.getJavaType()), "Expected field %s to be type %s but is %s", field, expected, actual);
    }

    @Override
    public void close() {
    }

}
