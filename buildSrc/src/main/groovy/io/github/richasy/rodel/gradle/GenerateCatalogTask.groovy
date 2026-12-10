package io.github.richasy.rodel.gradle

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction

import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.zip.ZipFile

abstract class GenerateCatalogTask extends DefaultTask {

    @InputDirectory
    abstract DirectoryProperty getStagingDir()

    @InputFile
    abstract RegularFileProperty getMonorepoEntriesFile()

    @InputFile
    abstract RegularFileProperty getExternalEntriesFile()

    @InputDirectory
    @Optional
    abstract DirectoryProperty getStaticIconsDir()

    @Input
    abstract Property<String> getReleaseRepository()

    @Input
    abstract Property<String> getReleaseTag()

    @OutputDirectory
    abstract DirectoryProperty getOutputDir()

    @TaskAction
    void generate() {
        File staging = stagingDir.get().asFile
        File outDir = outputDir.get().asFile
        outDir.mkdirs()

        outDir.listFiles()?.each { File f ->
            if (f.isFile()) f.delete()
        }

        String repo = releaseRepository.get()
        String tag = releaseTag.get()
        String encodedTag = URLEncoder.encode(tag, StandardCharsets.UTF_8).replace('+', '%20')
        String baseDownloadUrl = "https://github.com/${repo}/releases/download/${encodedTag}"

        def slurper = new JsonSlurper()
        Map monorepoConfig = slurper.parse(monorepoEntriesFile.get().asFile) as Map
        Map externalConfig = slurper.parse(externalEntriesFile.get().asFile) as Map

        Map<String, Map> monorepoDefs = [:]
        Set<String> internalMonorepoIds = [] as Set
        (monorepoConfig.entries as List<Map>).each { Map entry ->
            String entryId = entry.id as String
            monorepoDefs[entryId] = entry
            if (entry.internal == true) {
                internalMonorepoIds.add(entryId)
            }
        }

        Map<String, List<Map>> artifactsById = [:].withDefault { [] }
        Map<String, byte[]> extractedIcons = [:]
        Map<String, String> extractedIconMcVersion = [:]
        Map<String, String> extractedIconLoader = [:]

        List<File> stagedJars = []
        staging.eachFileRecurse { File f ->
            if (f.isFile() && f.name.endsWith('.jar')) {
                stagedJars.add(f)
            }
        }
        stagedJars.sort { it.absolutePath }

        if (stagedJars.isEmpty()) {
            throw new GradleException("No staged mod JARs found under ${staging}")
        }

        stagedJars.each { File jarFile ->
            String rel = staging.toPath().relativize(jarFile.toPath()).toString().replace('\\', '/')
            String[] parts = rel.split('/')
            if (parts.length != 3) {
                throw new GradleException("Unexpected staged artifact path (expected <mc>/<loader>/<file>.jar): ${rel}")
            }
            String mcVersion = parts[0]
            String loader = parts[1]

            Map scanned = scanJarArchive(jarFile, loader)
            String id = scanned.id as String
            String version = scanned.version as String
            Map defEntry = monorepoDefs[id]
            if (defEntry == null) {
                throw new GradleException("Staged JAR mod id '${id}' (${rel}) is not registered in monorepo-entries.json")
            }
            if (internalMonorepoIds.contains(id)) {
                logger.lifecycle("Skipping staged artifact '{}' because monorepo entry '{}' is marked internal.", rel, id)
                return
            }

            String sha1 = computeHash(jarFile, 'SHA-1')
            String sha256 = computeHash(jarFile, 'SHA-256')
            long size = jarFile.length()

            String filePrefix = (defEntry.filePrefix ?: id) as String
            String releaseFileName = version.contains("+${mcVersion}")
                ? "${filePrefix}-${version}-${loader}.jar"
                : "${filePrefix}-${version}-mc${mcVersion}-${loader}.jar"
            // Use '-' instead of '+' in release asset filenames to avoid URL-encoding surprises on GitHub Releases.
            String assetFileName = releaseFileName.replace('+', '-')

            File destFile = new File(outDir, assetFileName)
            Files.copy(jarFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING)

            if (scanned.iconBytes != null && shouldReplaceIcon(extractedIconMcVersion[id], extractedIconLoader[id], mcVersion, loader)) {
                extractedIcons[id] = scanned.iconBytes as byte[]
                extractedIconMcVersion[id] = mcVersion
                extractedIconLoader[id] = loader
            }

            List<Map> requires = resolveMonorepoRequires(defEntry, scanned, mcVersion, loader)
            String encodedFileName = URLEncoder.encode(assetFileName, StandardCharsets.UTF_8).replace('+', '%20')

            Map existing = artifactsById[id].find { Map item ->
                item.sha256 == sha256 && item.version == version && (item.minecraftVersions as List) == [mcVersion]
            }
            if (existing != null) {
                List<String> loaders = existing.loaders as List<String>
                if (!loaders.contains(loader)) {
                    loaders.add(loader)
                }
                destFile.delete()
            } else {
                artifactsById[id].add([
                    minecraftVersions: [mcVersion],
                    loaders          : [loader],
                    version          : version,
                    fileName         : assetFileName,
                    downloadUrl      : "${baseDownloadUrl}/${encodedFileName}",
                    sha1             : sha1,
                    sha256           : sha256,
                    size             : size,
                    metadataFormat   : scanned.metadataFormat,
                    requires         : requires,
                    metadata         : scanned.metadata
                ])
            }
        }

        List<Map> finalEntries = []
        (monorepoConfig.entries as List<Map>).each { Map defEntry ->
            String id = defEntry.id as String
            if (defEntry.internal == true) {
                logger.lifecycle("Skipping internal monorepo entry '{}' from catalog and release assets.", id)
                return
            }
            List<Map> artifacts = artifactsById[id]
            if (artifacts == null || artifacts.isEmpty()) {
                logger.warn("Skipping monorepo entry '${id}' with no staged artifacts.")
                return
            }

            String iconUrl = publishIcon(id, extractedIcons[id], staticIconsDir.orNull?.asFile, outDir, baseDownloadUrl)
            artifacts.sort { a, b ->
                int cmp = ((b.minecraftVersions as List)[0] as String) <=> ((a.minecraftVersions as List)[0] as String)
                if (cmp != 0) return cmp
                return ((a.loaders as List)[0] as String) <=> ((b.loaders as List)[0] as String)
            }

            Map entryObj = [
                id       : id,
                kind     : defEntry.kind ?: 'mods',
                name     : defEntry.name,
                summary  : defEntry.summary,
                summaryZh: defEntry.summaryZh ?: defEntry.summary,
                visible  : defEntry.visible != null ? defEntry.visible : true,
                source   : 'monorepo',
                homepage : defEntry.homepage,
                license  : defEntry.license ?: 'MIT',
                artifacts: artifacts
            ]
            if (iconUrl != null) {
                entryObj.iconUrl = iconUrl
            }
            finalEntries.add(entryObj)
        }

        File cacheDir = new File(project.layout.buildDirectory.asFile.get(), 'external-cache')
        cacheDir.mkdirs()
        HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build()

        Set<String> internalExternalIds = [] as Set
        (externalConfig.entries as List<Map>).each { Map extEntry ->
            String id = extEntry.id as String
            if (extEntry.internal == true) {
                internalExternalIds.add(id)
                logger.lifecycle("Skipping internal external entry '{}' from catalog and release assets.", id)
                return
            }
            String kind = (extEntry.kind ?: 'mods') as String
            List<Map> verifiedArtifacts = []
            byte[] discoveredIcon = null

            (extEntry.artifacts as List<Map>).each { Map rawArtifact ->
                String url = rawArtifact.downloadUrl as String
                String fileName = rawArtifact.fileName as String
                String expectedSha256 = rawArtifact.expectedSha256 as String
                boolean mirrorToRelease = rawArtifact.mirrorToRelease == true
                File cachedFile = resolveExternalFile(http, url, fileName, expectedSha256, cacheDir, project)
                String finalDownloadUrl = url
                if (mirrorToRelease) {
                    File destAsset = new File(outDir, fileName)
                    Files.copy(cachedFile.toPath(), destAsset.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    String encodedAsset = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace('+', '%20')
                    finalDownloadUrl = "${baseDownloadUrl}/${encodedAsset}"
                }

                String sha1 = computeHash(cachedFile, 'SHA-1')
                String sha256 = computeHash(cachedFile, 'SHA-256')
                long size = cachedFile.length()

                if (expectedSha256 && !expectedSha256.equalsIgnoreCase(sha256)) {
                    throw new GradleException("SHA-256 mismatch for external artifact ${fileName}: expected ${expectedSha256}, actual ${sha256}")
                }

                String metadataFormat
                Map metadata
                String version = rawArtifact.version as String
                if (kind == 'resourcepacks') {
                    Map scannedPack = scanResourcePackArchive(cachedFile)
                    metadataFormat = 'pack.mcmeta'
                    metadata = scannedPack.metadata as Map
                    if (discoveredIcon == null && scannedPack.iconBytes != null) {
                        discoveredIcon = scannedPack.iconBytes as byte[]
                    }
                } else {
                    String primaryLoader = ((rawArtifact.loaders as List)[0]) as String
                    Map scannedJar = scanJarArchive(cachedFile, primaryLoader)
                    String scannedId = scannedJar.id as String
                    if (scannedId != id) {
                        throw new GradleException("External mod '${fileName}' declared mod id '${scannedId}', expected '${id}'")
                    }
                    metadataFormat = scannedJar.metadataFormat as String
                    metadata = scannedJar.metadata as Map
                    if (!version) {
                        version = scannedJar.version as String
                    }
                    if (discoveredIcon == null && scannedJar.iconBytes != null) {
                        discoveredIcon = scannedJar.iconBytes as byte[]
                    }
                }

                verifiedArtifacts.add([
                    minecraftVersions: rawArtifact.minecraftVersions,
                    loaders          : rawArtifact.loaders,
                    version          : version,
                    fileName         : fileName,
                    downloadUrl      : finalDownloadUrl,
                    sha1             : sha1,
                    sha256           : sha256,
                    size             : size,
                    metadataFormat   : metadataFormat,
                    requires         : rawArtifact.requires ?: [],
                    metadata         : metadata
                ])
            }

            String iconUrl = publishIcon(id, discoveredIcon, staticIconsDir.orNull?.asFile, outDir, baseDownloadUrl)
            Map entryObj = [
                id       : id,
                kind     : kind,
                name     : extEntry.name,
                summary  : extEntry.summary,
                summaryZh: extEntry.summaryZh ?: extEntry.summary,
                visible  : extEntry.visible != null ? extEntry.visible : true,
                source   : 'external',
                homepage : extEntry.homepage,
                license  : extEntry.license ?: 'Unknown',
                artifacts: verifiedArtifacts
            ]
            if (iconUrl != null) {
                entryObj.iconUrl = iconUrl
            }
            finalEntries.add(entryObj)
        }

        Set<String> allIds = finalEntries.collect { it.id as String }.toSet()
        Set<String> allInternalIds = (internalMonorepoIds + internalExternalIds) as Set
        finalEntries.each { Map entry ->
            (entry.artifacts as List<Map>).each { Map art ->
                (art.requires as List<Map>).each { Map req ->
                    String reqId = req.id as String
                    if (!allIds.contains(reqId)) {
                        if (allInternalIds.contains(reqId)) {
                            throw new GradleException("Entry '${entry.id}' references internal dependency '${reqId}', which is excluded from the release catalog.")
                        }
                        throw new GradleException("Entry '${entry.id}' references unknown dependency '${reqId}' in catalog.")
                    }
                }
            }
        }

        Map catalog = [
            schemaVersion: 1,
            generatedAt  : Instant.now().toString(),
            releaseTag   : tag,
            repository   : repo,
            entries      : finalEntries
        ]

        File catalogFile = new File(outDir, 'catalog.json')
        catalogFile.setText(JsonOutput.prettyPrint(JsonOutput.toJson(catalog)) + '\n', 'UTF-8')
        int artifactCount = finalEntries.sum { (it.artifacts as List).size() } as int
        logger.lifecycle("Generated ${catalogFile} with ${finalEntries.size()} entries (${artifactCount} artifacts).")
    }

    protected static List<Map> resolveMonorepoRequires(Map defEntry, Map scanned, String mcVersion, String loader) {
        Map<String, String> reqMap = new LinkedHashMap<>()
        Map scannedDepends = (scanned.depends ?: [:]) as Map

        if (loader in ['fabric', 'quilt']) {
            if (scannedDepends.containsKey('fabric-api')) {
                reqMap['fabric-api'] = normalizeRange(scannedDepends['fabric-api'])
            }
            if (scannedDepends.containsKey('rodel_ui_runtime')) {
                reqMap['rodel_ui_runtime'] = normalizeRange(scannedDepends['rodel_ui_runtime'])
            }
        }

        List<Map> extraRequires = (defEntry.extraRequires ?: []) as List<Map>
        extraRequires.each { Map rule ->
            List<String> ruleMcs = (rule.minecraftVersions ?: []) as List<String>
            List<String> ruleLoaders = (rule.loaders ?: []) as List<String>
            boolean mcMatch = ruleMcs.isEmpty() || ruleMcs.contains(mcVersion)
            boolean loaderMatch = ruleLoaders.isEmpty() || ruleLoaders.contains(loader)
            if (mcMatch && loaderMatch) {
                String depId = rule.id as String
                if (!reqMap.containsKey(depId)) {
                    reqMap[depId] = (rule.versionRange ?: '*') as String
                }
            }
        }

        return reqMap.collect { k, v -> [id: k, versionRange: v] }
    }

    protected static String normalizeRange(Object value) {
        if (value == null) return '*'
        if (value instanceof List) {
            return (value as List).collect { it.toString() }.join(' || ')
        }
        return value.toString()
    }

    protected static String publishIcon(String id, byte[] extractedBytes, File staticIcons, File outDir, String baseDownloadUrl) {
        byte[] bytes = null
        if (staticIcons != null) {
            File overrideIcon = new File(staticIcons, "${id}.png")
            if (overrideIcon.isFile()) {
                bytes = overrideIcon.bytes
            }
        }
        if (bytes == null) {
            bytes = extractedBytes
        }
        if (bytes == null || bytes.length == 0) {
            return null
        }
        String iconFileName = "icon-${id}.png"
        new File(outDir, iconFileName).bytes = bytes
        return "${baseDownloadUrl}/${iconFileName}"
    }

    protected static Map scanJarArchive(File jarFile, String loader) {
        new ZipFile(jarFile).withCloseable { ZipFile zip ->
            if (loader in ['fabric', 'quilt']) {
                def entry = zip.getEntry('fabric.mod.json')
                if (entry == null) {
                    throw new GradleException("Missing fabric.mod.json in ${jarFile}")
                }
                Map data = new JsonSlurper().parse(zip.getInputStream(entry), 'UTF-8') as Map
                byte[] iconBytes = null
                if (data.icon instanceof String) {
                    def iconEntry = zip.getEntry(data.icon as String)
                    if (iconEntry != null) {
                        iconBytes = zip.getInputStream(iconEntry).bytes
                    }
                }
                Map depends = (data.depends instanceof Map) ? (data.depends as Map) : [:]
                Map compactMeta = [
                    id         : data.id,
                    version    : data.version,
                    name       : data.name ?: data.id,
                    environment: data.environment ?: '*',
                    depends    : depends
                ]
                return [
                    id            : data.id as String,
                    version       : data.version as String,
                    metadataFormat: 'fabric.mod.json',
                    depends       : depends,
                    metadata      : compactMeta,
                    iconBytes     : iconBytes
                ]
            }

            String tomlPath = loader == 'neoforge' ? 'META-INF/neoforge.mods.toml' : 'META-INF/mods.toml'
            def tomlEntry = zip.getEntry(tomlPath)
            if (tomlEntry == null) {
                throw new GradleException("Missing ${tomlPath} in ${jarFile}")
            }
            String text = zip.getInputStream(tomlEntry).getText('UTF-8')
            String modId = matchToml(text, 'modId')
            String version = matchToml(text, 'version')
            String displayName = matchToml(text, 'displayName') ?: modId
            String iconPath = matchToml(text, 'iconFile') ?: matchToml(text, 'logoFile')
            if (!modId || !version) {
                throw new GradleException("Could not extract modId/version from ${tomlPath} in ${jarFile}")
            }
            byte[] iconBytes = null
            if (iconPath) {
                def iconEntry = zip.getEntry(iconPath)
                if (iconEntry != null) {
                    iconBytes = zip.getInputStream(iconEntry).bytes
                }
            }
            return [
                id            : modId,
                version       : version,
                metadataFormat: tomlPath,
                depends       : [:],
                metadata      : [
                    modId      : modId,
                    version    : version,
                    displayName: displayName
                ],
                iconBytes     : iconBytes
            ]
        }
    }

    protected static Map scanResourcePackArchive(File zipFile) {
        new ZipFile(zipFile).withCloseable { ZipFile zip ->
            def entry = zip.getEntry('pack.mcmeta')
            if (entry == null) {
                throw new GradleException("Missing pack.mcmeta in resource pack ${zipFile}")
            }
            Map data = new JsonSlurper().parse(zip.getInputStream(entry), 'UTF-8') as Map
            byte[] iconBytes = null
            def iconEntry = zip.getEntry('pack.png')
            if (iconEntry != null) {
                iconBytes = zip.getInputStream(iconEntry).bytes
            }
            return [
                metadata : data,
                iconBytes: iconBytes
            ]
        }
    }

    protected static String matchToml(String text, String key) {
        def matcher = (text =~ /(?m)^\s*${key}\s*=\s*"([^"]+)"/)
        return matcher.find() ? matcher.group(1) : null
    }

    protected static File resolveExternalFile(HttpClient http, String url, String fileName, String expectedSha256, File cacheDir, org.gradle.api.Project proj) {
        String localOverride = proj.findProperty("externalFile.${fileName}")?.toString()
        if (localOverride) {
            File local = new File(localOverride)
            if (local.isFile()) {
                return local
            }
        }
        File preStaged = new File(cacheDir, fileName)
        if (preStaged.isFile() && preStaged.length() > 0) {
            if (!expectedSha256 || computeHash(preStaged, 'SHA-256').equalsIgnoreCase(expectedSha256)) {
                return preStaged
            }
        }
        String key = computeStringSha256(url).substring(0, 12)
        File target = new File(cacheDir, "${key}-${fileName}")
        if (target.isFile() && target.length() > 0) {
            if (!expectedSha256 || computeHash(target, 'SHA-256').equalsIgnoreCase(expectedSha256)) {
                return target
            }
        }
        File temp = new File(cacheDir, "${key}-${fileName}.tmp")
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofMinutes(3))
            .header('User-Agent', 'Rodel.MinecraftMods-CatalogGenerator/1.0')
            .GET()
            .build()
        HttpResponse<java.nio.file.Path> resp = http.send(req, HttpResponse.BodyHandlers.ofFile(temp.toPath()))
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            temp.delete()
            throw new GradleException("Failed to download external artifact ${url}: HTTP ${resp.statusCode()}")
        }
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        return target
    }

    protected static String computeHash(File file, String algorithm) {
        MessageDigest md = MessageDigest.getInstance(algorithm)
        file.withInputStream { InputStream ins ->
            byte[] buf = new byte[65536]
            int n
            while ((n = ins.read(buf)) > 0) {
                md.update(buf, 0, n)
            }
        }
        return md.digest().collect { String.format('%02x', it) }.join('')
    }

    protected static boolean shouldReplaceIcon(String currentMc, String currentLoader, String candidateMc, String candidateLoader) {
        if (currentMc == null) return true
        int verCmp = compareMcVersions(candidateMc, currentMc)
        if (verCmp != 0) return verCmp > 0
        return currentLoader != 'fabric' && candidateLoader == 'fabric'
    }

    protected static int compareMcVersions(String a, String b) {
        List<Integer> pa = a.split('\\.').collect { it.isInteger() ? it.toInteger() : 0 }
        List<Integer> pb = b.split('\\.').collect { it.isInteger() ? it.toInteger() : 0 }
        int len = Math.max(pa.size(), pb.size())
        for (int i = 0; i < len; i++) {
            int va = i < pa.size() ? pa[i] : 0
            int vb = i < pb.size() ? pb[i] : 0
            if (va != vb) return va <=> vb
        }
        return a <=> b
    }

    protected static String computeStringSha256(String value) {
        MessageDigest md = MessageDigest.getInstance('SHA-256')
        md.update(value.getBytes(StandardCharsets.UTF_8))
        return md.digest().collect { String.format('%02x', it) }.join('')
    }
}
