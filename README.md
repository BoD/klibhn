# KLibHn

[![Maven Central](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Frepo1.maven.org%2Fmaven2%2Forg%2Fjraf%2Fklibhn%2Fklibhn-jvm%2Fmaven-metadata.xml&style=flat-square&label=maven-central&color=%235C96B2&strategy=latestProperty)](https://central.sonatype.com/artifact/org.jraf.klibhn/klibhn)
&nbsp;&nbsp;&nbsp;&nbsp;&nbsp;[![Snapshots](https://img.shields.io/maven-metadata/v?metadataUrl=https%3A%2F%2Fcentral.sonatype.com%2Frepository%2Fmaven-snapshots%2Forg%2Fjraf%2Fklibhn%2Fklibhn-jvm%2Fmaven-metadata.xml&style=flat-square&label=snapshots&color=%2315252D&strategy=latestProperty)](https://central.sonatype.com/repository/maven-snapshots/org/jraf/klibhn/klibhn-jvm/maven-metadata.xml)

A [Hacker News](https://news.ycombinator.com/) client library for Kotlin.

KLibHn is a Kotlin Multiplatform library to retrieve paginated lists of stories, and individual stories with their comment threads,
from Hacker News.

Note: there is an [official Hacker News API](https://github.com/hackernews/api), but it requires to make one request per story or comment,
which is very inefficient. There is also the [Algolia HN API](https://hn.algolia.com/api), but it doesn't return comments sorted by their
rank,
making it unsuitable for a proper Hacker News client. Therefore this library parses the Hacker News website's HTML with a bunch of regular
expressions. This is far from ideal of course, but the website has been remarkably stable over the years.

## Usage

Add the library to your Kotlin project:

```kotlin
dependencies {
  implementation("org.jraf.klibhn:klibhn:$latest_version")
}
```

Create an `HnClient` and fetch stories and comments from a coroutine.

```kotlin
import org.jraf.klibhn.client.HnClient
import org.jraf.klibhn.client.getStories

suspend fun printStory() {
  HnClient().use { client ->
    val page = client.getStories().getOrThrow()
    val firstStory = page.stories.firstOrNull() ?: return
    val story = client.getStoryWithComments(firstStory.id).getOrThrow()
    println("${story.title} (${story.commentCount} comments)")
  }
}
```

`getStories` and `getStoryWithComments` return Kotlin `Result` values. By default, `getStories()` fetches the best stories from the past
48 hours. Pass `HnClient.SortBy.New(next = null)` to start with the newest stories, `HnClient.SortBy.Pool(next = null)` for the
[second-chance pool](https://news.ycombinator.com/pool), or pass `page.nextPage` to `getStories` to continue with the same feed.

See the [simple sample](samples/simple/src/commonMain/kotlin/org/jraf/klibhn/sample/simple/Simple.kt) for a complete example and the
[terminal client](samples/tui) for an interactive one.
