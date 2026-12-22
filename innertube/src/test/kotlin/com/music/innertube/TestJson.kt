/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.innertube

import com.music.innertube.models.response.NextResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertNotNull
import org.junit.Test

class TestJson {
    @Test
    fun parsesMusicQueueChipCloud() {
        val json = Json { ignoreUnknownKeys = true }
        val response =
            json.decodeFromString<NextResponse>(
                """
                {
                  "contents": {
                    "twoColumnWatchNextResults": null,
                    "singleColumnMusicWatchNextResultsRenderer": {
                      "tabbedRenderer": {
                        "watchNextTabbedResultsRenderer": {
                          "tabs": [{"tabRenderer": {
                            "title": null,
                            "endpoint": null,
                            "content": {
                              "sectionListRenderer": null,
                              "musicQueueRenderer": {
                                "content": null,
                                "header": null,
                                "subHeaderChipCloud": {"chipCloudRenderer": {"chips": []}}
                              }
                            }
                          }}]
                        }
                      }
                    }
                  },
                  "continuationContents": null,
                  "currentVideoEndpoint": null
                }
                """
                    .trimIndent(),
            )

        val queue =
            response.contents.singleColumnMusicWatchNextResultsRenderer
                ?.tabbedRenderer
                ?.watchNextTabbedResultsRenderer
                ?.tabs
                ?.firstOrNull()
                ?.tabRenderer
                ?.content
                ?.musicQueueRenderer
        assertNotNull(queue?.subHeaderChipCloud?.chipCloudRenderer)
    }
}
