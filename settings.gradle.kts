pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.google\\.android.*")
                includeGroup("com.google.testing.platform")
            }
        }
        mavenCentral()
        // Gradle caches the exact pure-Python wheel for offline builds. No pip, index or
        // build scripts run. The resolver checks its SHA-256 before unpacking anything.
        exclusiveContent {
            forRepository {
                ivy {
                    name = "YouTubeResolverWheel"
                    url = uri("https://files.pythonhosted.org/packages/c8/b0/648ddb4e9c0a03af66f85e363f8034def1ca281c48e73118238e00676299/")
                    patternLayout { artifact("[artifact]-[revision]-py3-none-any.[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("org.yt-dlp", "yt_dlp") }
        }
    }
}

rootProject.name = "suna-android"
include(":app", ":core", ":resolver", ":benchmark")
