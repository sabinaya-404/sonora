package app.sonora.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountPageParserTest {
    private fun obj(json: String): JsonObject = Json.parseToJsonElement(json.trimIndent()).jsonObject

    private val likedPlaylistsPageWithMappedCreateItem =
        """
        {
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "itemSectionRenderer": {
                              "contents": [
                                {
                                  "gridRenderer": {
                                    "items": [
                                      {"musicTwoRowItemRenderer": {
                                        "title": {"runs": [{"text": "New playlist", "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLcreate", "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"}}}]},
                                        "subtitle": {"runs": [{"text": "Playlist"}]},
                                        "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/create.jpg"}]}}}
                                      }},
                                      {"musicTwoRowItemRenderer": {
                                        "title": {"runs": [{"text": "Road Trip", "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLabc123", "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"}}}]},
                                        "subtitle": {"runs": [{"text": "Playlist"}, {"text": " \u2022 "}, {"text": "Test User"}]},
                                        "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [
                                          {"url": "https://img/small.jpg", "width": 60, "height": 60},
                                          {"url": "https://img/road.jpg", "width": 544, "height": 544}
                                        ]}}}
                                      }},
                                      {"musicTwoRowItemRenderer": {
                                        "title": {"runs": [{"text": "Late Night", "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLxyz789", "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"}}}]},
                                        "subtitle": {"runs": [{"text": "Playlist"}]},
                                        "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/night.jpg"}]}}}
                                      }}
                                    ],
                                    "continuations": [{"nextContinuationData": {"continuation": "token-1"}}]
                                  }
                                }
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          },
          "responseContext": {"visitorData": "visitor"}
        }
        """

    @Test
    fun likedPlaylistsSkipsCreateItemOnFirstPage() {
        val page = AccountPageParser.parseLibraryPage(obj(likedPlaylistsPageWithMappedCreateItem), skipFirstItem = true)

        assertEquals(listOf("Road Trip", "Late Night"), page.items.map { it.title })
        assertEquals(listOf("PLabc123", "PLxyz789"), page.items.map { it.id })
        assertEquals(listOf("VLPLabc123", "VLPLxyz789"), page.items.map { it.browseId })
        assertTrue(page.items.all { it.kind == RemoteItemKind.PLAYLIST })
        assertEquals("https://img/road.jpg", page.items.first().thumbnailUrl)
        assertEquals("Playlist \u2022 Test User", page.items.first().subtitle)
        assertEquals("token-1", page.continuation)
    }

    @Test
    fun firstPageWithoutSkipKeepsFirstPlaylist() {
        val page = AccountPageParser.parseLibraryPage(obj(likedPlaylistsPageWithMappedCreateItem), skipFirstItem = false)

        assertEquals(listOf("New playlist", "Road Trip", "Late Night"), page.items.map { it.title })
        assertEquals("PLcreate", page.items.first().id)
    }

    @Test
    fun navButtonCreateItemIsSkippedAndUnknownRenderersAreDropped() {
        val root =
            obj(
                """
                {"contents": {"sectionListRenderer": {"contents": [{"gridRenderer": {
                  "items": [
                    {"musicNavigationButtonRenderer": {"buttonText": {"runs": [{"text": "New playlist"}]}}},
                    {"musicTwoRowItemRenderer": {
                      "title": {"runs": [{"text": "Saved Mix", "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLsaved"}}}]},
                      "subtitle": {"runs": [{"text": "Playlist"}]}
                    }},
                    {"unknownRenderer": {"title": {"simpleText": "Ignored"}}},
                    {"musicTwoRowItemRenderer": {
                      "title": {"runs": [{"text": "No Endpoint"}]},
                      "subtitle": {"runs": [{"text": "Playlist"}]}
                    }}
                  ]
                }}]}}}
                """,
            )

        val page = AccountPageParser.parseLibraryPage(root, skipFirstItem = true)

        assertEquals(listOf("Saved Mix"), page.items.map { it.title })
        assertEquals("PLsaved", page.items.single().id)
        assertNull(page.continuation)
    }

    @Test
    fun albumsGridParsesAlbumCardsWithArtists() {
        val root =
            obj(
                """
                {"contents": {"sectionListRenderer": {"contents": [{"gridRenderer": {
                  "items": [{"musicTwoRowItemRenderer": {
                    "title": {"runs": [{"text": "First Light", "navigationEndpoint": {"browseEndpoint": {"browseId": "MPREb_album1", "pageType": "MUSIC_PAGE_TYPE_ALBUM"}}}]},
                    "subtitle": {"runs": [
                      {"text": "Album"},
                      {"text": " \u2022 "},
                      {"text": "Artist Name", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCartist1", "pageType": "MUSIC_PAGE_TYPE_ARTIST"}}},
                      {"text": " \u2022 "},
                      {"text": "2020"}
                    ]},
                    "thumbnailRenderer": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/album.jpg"}]}}}
                  }}],
                  "continuations": [{"nextContinuationData": {"continuation": "albums-more"}}]
                }}]}}}
                """,
            )

        val page = AccountPageParser.parseLibraryPage(root, skipFirstItem = false)

        val album = page.items.single()
        assertEquals(RemoteItemKind.ALBUM, album.kind)
        assertEquals("MPREb_album1", album.id)
        assertEquals("MPREb_album1", album.browseId)
        assertEquals("First Light", album.title)
        assertEquals("https://img/album.jpg", album.thumbnailUrl)
        assertTrue(album.subtitle.orEmpty().contains("Artist Name"))
        assertEquals("albums-more", page.continuation)
    }

    @Test
    fun artistsShelfParsesResponsiveRows() {
        val root =
            obj(
                """
                {"contents": {"sectionListRenderer": {"contents": [{"musicShelfRenderer": {
                  "contents": [
                    {"musicResponsiveListItemRenderer": {
                      "flexColumns": [
                        {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Artist One", "navigationEndpoint": {"browseEndpoint": {"browseId": "UC111", "pageType": "MUSIC_PAGE_TYPE_ARTIST"}}}]}}},
                        {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "1.2M subscribers"}]}}}
                      ],
                      "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/a1.jpg"}]}}}
                    }},
                    {"musicResponsiveListItemRenderer": {
                      "navigationEndpoint": {"browseEndpoint": {"browseId": "UC222", "pageType": "MUSIC_PAGE_TYPE_LIBRARY_ARTIST"}},
                      "flexColumns": [
                        {"musicResponsiveListItemFlexColumnRenderer": {"text": {"simpleText": "Artist Two"}}},
                        {"musicResponsiveListItemFlexColumnRenderer": {"text": {"simpleText": "500K subscribers"}}}
                      ]
                    }}
                  ],
                  "continuations": [{"nextContinuationData": {"continuation": "artists-more"}}]
                }}]}}}
                """,
            )

        val page = AccountPageParser.parseLibraryPage(root)

        assertEquals(listOf("UC111", "UC222"), page.items.map { it.id })
        assertTrue(page.items.all { it.kind == RemoteItemKind.ARTIST })
        assertEquals("Artist One", page.items.first().title)
        assertEquals("1.2M subscribers", page.items.first().subtitle)
        assertEquals("https://img/a1.jpg", page.items.first().thumbnailUrl)
        assertEquals("artists-more", page.continuation)
    }

    @Test
    fun playlistPageParsesHeaderAndSongs() {
        val page = AccountPageParser.parsePlaylistPage(obj(playlistPage))

        assertEquals("Road Trip", page.title)
        assertEquals("https://img/road.jpg", page.thumbnailUrl)
        assertEquals("next-token", page.continuation)
        assertEquals(listOf("Song One", "Song Two"), page.items.map { it.title })
        val first = page.items.first()
        assertEquals(RemoteItemKind.SONG, first.kind)
        assertEquals("vid00000001", first.id)
        assertEquals(listOf("Artist A", "Artist B"), first.artists)
        assertEquals("Album X", first.album)
        assertEquals(225, first.durationSeconds)
        assertEquals("https://img/song.jpg", first.thumbnailUrl)
        val second = page.items.last()
        assertEquals("vid00000002", second.id)
        assertEquals(listOf("Artist C"), second.artists)
        assertEquals(245, second.durationSeconds)
    }

    @Test
    fun playlistContinuationParsesSongsAndTrailingCursor() {
        val root =
            obj(
                """
                {"continuationContents": {"musicPlaylistShelfContinuation": {"contents": [
                  {"musicResponsiveListItemRenderer": {
                    "playlistItemData": {"videoId": "vid00000003"},
                    "flexColumns": [
                      {"musicResponsiveListItemFlexColumnRenderer": {"text": {"simpleText": "Song Three"}}},
                      {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Artist D"}]}}}
                    ],
                    "lengthText": {"runs": [{"text": "1:00"}]}
                  }},
                  {"continuationItemRenderer": {"continuationCommand": {"token": "next-token-2"}}}
                ]}}}
                """,
            )

        val page = AccountPageParser.parsePlaylistPage(root)

        assertNull(page.title)
        assertEquals(listOf("Song Three"), page.items.map { it.title })
        assertEquals(60, page.items.single().durationSeconds)
        assertEquals("next-token-2", page.continuation)
    }

    @Test
    fun appendedContinuationItemsAreParsedForLibraryPages() {
        val root =
            obj(
                """
                {"onResponseReceivedActions": [{"appendContinuationItemsAction": {"continuationItems": [
                  {"musicTwoRowItemRenderer": {
                    "title": {"runs": [{"text": "More Playlists", "navigationEndpoint": {"browseEndpoint": {"browseId": "VLPLmore"}}}]},
                    "subtitle": {"runs": [{"text": "Playlist"}]}
                  }},
                  {"continuationItemRenderer": {"continuationCommand": {"token": "after-actions"}}}
                ]}}]}
                """,
            )

        val page = AccountPageParser.parseLibraryPage(root)

        assertEquals(listOf("More Playlists"), page.items.map { it.title })
        assertEquals("after-actions", page.continuation)
    }

    @Test
    fun clockParsingHandlesMinutesHoursAndInvalidInput() {
        assertEquals(225, AccountPageParser.parseClock("3:45"))
        assertEquals(3723, AccountPageParser.parseClock("1:02:03"))
        assertNull(AccountPageParser.parseClock("Album"))
        assertNull(AccountPageParser.parseClock("3:75:00:00"))
    }

    @Test
    fun autoPlaylistRulesFilterSystemMixIds() {
        listOf("LM", "VLLM", "RDPN", "VLRDPN", "SE", "VLSE").forEach { id ->
            assertTrue("expected $id to be filtered", RemoteLibrary.isAutoPlaylistId(id))
        }
        assertFalse(RemoteLibrary.isAutoPlaylistId("PLabc123"))
        assertFalse(RemoteLibrary.isAutoPlaylistId("VLPLabc123"))
    }

    @Test
    fun visiblePlaylistsDropsAutoPlaylistsAndNonPlaylistRows() {
        val items =
            listOf(
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "PLmine", browseId = "VLPLmine", title = "Mine"),
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "LM", browseId = "VLLM", title = "Liked Music"),
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "RDPN", browseId = "VLRDPN", title = "Radio"),
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "VLSE", browseId = "VLVLSE", title = "Shuffle"),
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "PLblank", browseId = "VLPLsaved", title = "Saved"),
                RemoteLibraryItem(RemoteItemKind.ARTIST, id = "UC1", title = "Not a playlist"),
                RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = " ", title = "Blank id"),
            )

        val visible = RemoteLibrary.visiblePlaylists(items)

        assertEquals(listOf("Mine", "Saved"), visible.map { it.title })
    }

    @Test
    fun playlistBrowseIdUsesPrefixedIdentifier() {
        val item = RemoteLibraryItem(RemoteItemKind.PLAYLIST, id = "PLabc123", browseId = null, title = "Mix")
        assertEquals("VLPLabc123", RemoteLibrary.playlistBrowseId(item))
        val alreadyPrefixed = item.copy(browseId = "VLPLabc123")
        assertEquals("VLPLabc123", RemoteLibrary.playlistBrowseId(alreadyPrefixed))
        val unprefixedBrowse = item.copy(browseId = "PLabc123")
        assertEquals("VLPLabc123", RemoteLibrary.playlistBrowseId(unprefixedBrowse))
    }

    @Test
    fun likedSongsUsesLikedMusicBrowseId() {
        assertEquals("VLLM", RemoteLibrary.LIKED_SONGS_BROWSE_ID)
    }

    @Test
    fun homeParsesTitledShelvesAndSkipsTastebuilder() {
        val home =
            obj(
                """
                {
                  "contents": {
                    "singleColumnBrowseResultsRenderer": {
                      "tabs": [
                        {
                          "tabRenderer": {
                            "content": {
                              "sectionListRenderer": {
                                "contents": [
                                  {
                                    "musicCarouselShelfRenderer": {
                                      "header": {
                                        "musicCarouselShelfBasicHeaderRenderer": {
                                          "title": {"runs": [{"text": "Quick picks"}]}
                                        }
                                      },
                                      "contents": [
                                        {
                                          "musicTwoRowItemRenderer": {
                                            "title": {"runs": [{"text": "Song A"}]},
                                            "subtitle": {
                                              "runs": [
                                                {
                                                  "text": "Artist A",
                                                  "navigationEndpoint": {
                                                    "browseEndpoint": {
                                                      "browseId": "UC123",
                                                      "pageType": "MUSIC_PAGE_TYPE_ARTIST"
                                                    }
                                                  }
                                                }
                                              ]
                                            },
                                            "navigationEndpoint": {"watchEndpoint": {"videoId": "vidA"}},
                                            "thumbnailRenderer": {
                                              "musicThumbnailRenderer": {
                                                "thumbnail": {"thumbnails": [{"url": "https://img/a.jpg"}]}
                                              }
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  },
                                  {
                                    "musicTastebuilderShelfRenderer": {
                                      "primaryText": {"runs": [{"text": "Tell us what you like"}]}
                                    }
                                  },
                                  {
                                    "musicShelfRenderer": {
                                      "title": {"runs": [{"text": "Mixed for you"}]},
                                      "contents": [
                                        {
                                          "musicResponsiveListItemRenderer": {
                                            "playlistItemData": {"videoId": "vidB"},
                                            "flexColumns": [
                                              {
                                                "musicResponsiveListItemFlexColumnRenderer": {
                                                  "text": {"runs": [{"text": "Song B"}]}
                                                }
                                              },
                                              {
                                                "musicResponsiveListItemFlexColumnRenderer": {
                                                  "text": {
                                                    "runs": [
                                                      {"text": "Artist B"},
                                                      {"text": " \u2022 "},
                                                      {"text": "3:10"}
                                                    ]
                                                  }
                                                }
                                              }
                                            ]
                                          }
                                        }
                                      ]
                                    }
                                  },
                                  {
                                    "musicCarouselShelfRenderer": {
                                      "contents": [
                                        {
                                          "musicTwoRowItemRenderer": {
                                            "title": {"runs": [{"text": "Untitled shelf"}]}
                                          }
                                        }
                                      ]
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
                """,
            )

        val sections = AccountPageParser.parseHomePage(home).sections

        assertEquals(listOf("Quick picks", "Mixed for you"), sections.map { it.title })
        val first = sections[0].items.single()
        assertEquals(RemoteItemKind.SONG, first.kind)
        assertEquals("vidA", first.id)
        assertEquals("Song A", first.title)
        assertEquals(listOf("Artist A"), first.artists)
        assertEquals("https://img/a.jpg", first.thumbnailUrl)
        val second = sections[1].items.single()
        assertEquals("vidB", second.id)
        assertEquals("Song B", second.title)
        assertEquals(listOf("Artist B"), second.artists)
        assertEquals(190, second.durationSeconds)
    }

    @Test
    fun homeKeepsPlaylistsAndAlbumsInShelves() {
        val home =
            obj(
                """
                {
                  "contents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": {"runs": [{"text": "New releases"}]}
                              }
                            },
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Mix One"}]},
                                  "navigationEndpoint": {
                                    "browseEndpoint": {
                                      "browseId": "VLRDTMAK5uy_one",
                                      "pageType": "MUSIC_PAGE_TYPE_PLAYLIST"
                                    }
                                  }
                                }
                              },
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Album One"}]},
                                  "navigationEndpoint": {
                                    "browseEndpoint": {
                                      "browseId": "MPREb_one",
                                      "pageType": "MUSIC_PAGE_TYPE_ALBUM"
                                    }
                                  }
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
                """,
            )

        val sections = AccountPageParser.parseHomePage(home).sections

        val items = sections.single().items
        assertEquals(RemoteItemKind.PLAYLIST, items[0].kind)
        assertEquals("RDTMAK5uy_one", items[0].id)
        assertEquals("VLRDTMAK5uy_one", items[0].browseId)
        assertEquals(RemoteItemKind.ALBUM, items[1].kind)
        assertEquals("MPREb_one", items[1].id)
    }

    @Test
    fun homeFirstPageExposesOuterAndShelfContinuations() {
        val home =
            obj(
                """
                {
                  "responseContext": {"visitorData": "visitor-1"},
                  "contents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": {"runs": [{"text": "Quick picks"}]}
                              }
                            },
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Song A"}]},
                                  "navigationEndpoint": {"watchEndpoint": {"videoId": "vidA"}}
                                }
                              }
                            ],
                            "continuations": [
                              {"nextContinuationData": {"continuation": "shelf-token-1"}}
                            ]
                          }
                        }
                      ],
                      "continuations": [
                        {"nextContinuationData": {"continuation": "outer-token-1"}}
                      ]
                    }
                  }
                }
                """,
            )

        val page = AccountPageParser.parseHomePage(home)

        assertEquals(listOf("vidA"), page.sections.single().items.map { it.id })
        assertEquals("shelf-token-1", page.sections.single().continuation)
        assertEquals(HomeContinuation("outer-token-1", "visitor-1"), page.continuation)
    }

    @Test
    fun homeContinuationPageParsesSectionsAndNextTokenAtEnd() {
        val home =
            obj(
                """
                {
                  "responseContext": {"visitorData": "visitor-2"},
                  "contents": {
                    "sectionListContinuation": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": {"runs": [{"text": "More mixes"}]}
                              }
                            },
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Song C"}]},
                                  "navigationEndpoint": {"watchEndpoint": {"videoId": "vidC"}}
                                }
                              }
                            ]
                          }
                        },
                        {
                          "continuationItemRenderer": {
                            "continuationEndpoint": {
                              "continuationCommand": {"token": "outer-token-2"}
                            }
                          }
                        }
                      ]
                    }
                  }
                }
                """,
            )

        val page = AccountPageParser.parseHomePage(home)

        assertEquals(listOf("More mixes"), page.sections.map { it.title })
        assertEquals(listOf("vidC"), page.sections.single().items.map { it.id })
        assertNull(page.sections.single().continuation)
        assertEquals(HomeContinuation("outer-token-2", "visitor-2"), page.continuation)
    }

    @Test
    fun homeWithoutContinuationsReturnsNullCursor() {
        val home =
            obj(
                """
                {
                  "contents": {
                    "sectionListRenderer": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": {"runs": [{"text": "Quick picks"}]}
                              }
                            },
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Song A"}]},
                                  "navigationEndpoint": {"watchEndpoint": {"videoId": "vidA"}}
                                }
                              }
                            ]
                          }
                        }
                      ]
                    }
                  }
                }
                """,
            )

        val page = AccountPageParser.parseHomePage(home)

        assertNull(page.continuation)
        assertNull(page.sections.single().continuation)
    }

    private val playlistPage =
        """
        {
          "header": {
            "musicEditablePlaylistDetailHeaderRenderer": {
              "header": {
                "musicResponsiveHeaderRenderer": {
                  "title": {"runs": [{"text": "Road Trip"}]},
                  "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/road.jpg"}]}}}
                }
              }
            }
          },
          "contents": {
            "singleColumnBrowseResultsRenderer": {
              "tabs": [
                {
                  "tabRenderer": {
                    "content": {
                      "sectionListRenderer": {
                        "contents": [
                          {
                            "musicPlaylistShelfRenderer": {
                              "contents": [
                                {"musicResponsiveListItemRenderer": {
                                  "flexColumns": [
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Song One", "navigationEndpoint": {"watchEndpoint": {"videoId": "vid00000001"}}}]}}},
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                                      {"text": "Artist A", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCaaa", "pageType": "MUSIC_PAGE_TYPE_ARTIST"}}},
                                      {"text": " & "},
                                      {"text": "Artist B", "navigationEndpoint": {"browseEndpoint": {"browseId": "UCbbb", "pageType": "MUSIC_PAGE_TYPE_ARTIST"}}}
                                    ]}}},
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [
                                      {"text": "Album X", "navigationEndpoint": {"browseEndpoint": {"browseId": "MPREb_xxx", "pageType": "MUSIC_PAGE_TYPE_ALBUM"}}}
                                    ]}}}
                                  ],
                                  "fixedColumns": [{"musicResponsiveListItemFixedColumnRenderer": {"text": {"simpleText": "3:45"}}}],
                                  "thumbnail": {"musicThumbnailRenderer": {"thumbnail": {"thumbnails": [{"url": "https://img/song.jpg"}]}}}
                                }},
                                {"musicResponsiveListItemRenderer": {
                                  "playlistItemData": {"videoId": "vid00000002"},
                                  "flexColumns": [
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"simpleText": "Song Two"}}},
                                    {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Artist C"}]}}}
                                  ],
                                  "lengthText": {"runs": [{"text": "4:05"}]},
                                  "overlay": {"musicItemThumbnailOverlayRenderer": {"content": {"musicPlayButtonRenderer": {"playNavigationEndpoint": {"watchEndpoint": {"videoId": "vid00000002"}}}}}}
                                }},
                                {"continuationItemRenderer": {"continuationCommand": {"token": "next-token"}}}
                              ]
                            }
                          }
                        ]
                      }
                    }
                  }
                }
              ]
            }
          }
        }
        """
}
