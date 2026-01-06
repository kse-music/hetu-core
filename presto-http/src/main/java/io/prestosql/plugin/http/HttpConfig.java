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


import io.airlift.configuration.Config;
import io.prestosql.spi.function.Mandatory;

import javax.validation.constraints.NotNull;
import java.net.URI;

public class HttpConfig {
    private URI metadata;

    @NotNull
    public URI getMetadata() {
        return metadata;
    }

    @Mandatory(name = "metadata-uri",
            description = "Request uri",
            defaultValue = "http://192.168.1.159:8080/v1/metadata",
            required = true)
    @Config("metadata-uri")
    public HttpConfig setMetadata(URI metadata) {
        this.metadata = metadata;
        return this;
    }
}
