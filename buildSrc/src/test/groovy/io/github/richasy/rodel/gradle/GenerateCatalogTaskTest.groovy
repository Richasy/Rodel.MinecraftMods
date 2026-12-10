package io.github.richasy.rodel.gradle

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.GradleException
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

import static org.junit.jupiter.api.Assertions.assertArrayEquals
import static org.junit.jupiter.api.Assertions.assertEquals
import static org.junit.jupiter.api.Assertions.assertFalse
import static org.junit.jupiter.api.Assertions.assertThrows
import static org.junit.jupiter.api.Assertions.assertTrue

class GenerateCatalogTaskTest {

    @TempDir
    Path tempDir

    @Test
    void skipsInternalMonorepoAndExternalEntriesFromAssetsAndCatalog() {
        File root = tempDir.toFile()
        File staging = new File(root, 'staging')
        File outDir = new File(root, 'dist')

        writeFabricJar(
            new File(staging, '26.4/fabric/public-mod.jar'),
            'public_mod',
            '1.0.0+26.4',
            'assets/public_mod/icon.png',
            'pub-icon'.getBytes(StandardCharsets.UTF_8)
        )
        writeFabricJar(
            new File(staging, '26.4/fabric/internal-mod.jar'),
            'hearthharvest',
            '0.6.0+26.4',
            'assets/hearthharvest/icon.png',
            'wip-icon'.getBytes(StandardCharsets.UTF_8)
        )

        File monorepoFile = writeJson(new File(root, 'monorepo.json'), [
            entries: [
                [
                    id        : 'public_mod',
                    kind      : 'mods',
                    filePrefix: 'public-mod',
                    name      : 'Public Mod',
                    summary   : 'Ready to ship',
                    visible   : true
                ],
                [
                    id        : 'hearthharvest',
                    kind      : 'mods',
                    filePrefix: 'hearthharvest',
                    name      : 'Hearth & Harvest',
                    summary   : 'Work in progress',
                    internal  : true,
                    visible   : true
                ]
            ]
        ])
        File externalFile = writeJson(new File(root, 'external.json'), [
            entries: [
                [
                    id       : 'wip_external',
                    kind     : 'mods',
                    name     : 'WIP External',
                    summary  : 'Should never be downloaded or emitted',
                    internal : true,
                    visible  : true,
                    artifacts: [
                        [
                            minecraftVersions: ['26.4'],
                            loaders          : ['fabric'],
                            version          : '0.1.0',
                            fileName         : 'wip-external.jar',
                            downloadUrl      : 'http://127.0.0.1:1/unreachable.jar'
                        ]
                    ]
                ]
            ]
        ])

        runTask(root, staging, monorepoFile, externalFile, outDir)

        Map catalog = new JsonSlurper().parse(new File(outDir, 'catalog.json')) as Map
        List<String> ids = (catalog.entries as List<Map>).collect { it.id as String }
        assertEquals(['public_mod'], ids)

        Set<String> emittedFiles = outDir.listFiles().collect { it.name }.toSet()
        assertTrue(emittedFiles.contains('public-mod-1.0.0-26.4-fabric.jar'))
        assertTrue(emittedFiles.contains('icon-public_mod.png'))
        assertFalse(emittedFiles.any { it.contains('hearthharvest') })
        assertFalse(emittedFiles.any { it.contains('wip_external') || it.contains('wip-external') })
    }

    @Test
    void failsWhenPublishedEntryRequiresInternalDependency() {
        File root = tempDir.toFile()
        File staging = new File(root, 'staging')
        File outDir = new File(root, 'dist')

        writeFabricJar(
            new File(staging, '26.4/fabric/consumer.jar'),
            'consumer_mod',
            '1.0.0+26.4',
            null,
            null
        )

        File monorepoFile = writeJson(new File(root, 'monorepo.json'), [
            entries: [
                [
                    id           : 'consumer_mod',
                    kind         : 'mods',
                    filePrefix   : 'consumer',
                    name         : 'Consumer',
                    summary      : 'Depends on internal entry',
                    visible      : true,
                    extraRequires: [
                        [id: 'hearthharvest', versionRange: '>=0.6.0', minecraftVersions: ['26.4'], loaders: ['fabric']]
                    ]
                ],
                [
                    id        : 'hearthharvest',
                    kind      : 'mods',
                    filePrefix: 'hearthharvest',
                    name      : 'Hearth & Harvest',
                    summary   : 'Work in progress',
                    internal  : true,
                    visible   : true
                ]
            ]
        ])
        File externalFile = writeJson(new File(root, 'external.json'), [entries: []])

        GradleException ex = assertThrows(GradleException) {
            runTask(root, staging, monorepoFile, externalFile, outDir)
        }
        assertTrue(ex.message.contains("internal dependency 'hearthharvest'"), "Unexpected error: ${ex.message}")
    }

    @Test
    void prefersNewestMinecraftVersionAndFabricLoaderForExtractedIcon() {
        File root = tempDir.toFile()
        File staging = new File(root, 'staging')
        File outDir = new File(root, 'dist')

        byte[] oldIcon = 'icon-1.21.1'.getBytes(StandardCharsets.UTF_8)
        byte[] forgeIcon = 'icon-26.4-forge'.getBytes(StandardCharsets.UTF_8)
        byte[] newestFabricIcon = 'icon-26.4-fabric'.getBytes(StandardCharsets.UTF_8)

        writeFabricJar(new File(staging, '1.21.1/fabric/demo.jar'), 'demo_mod', '0.1.0', 'assets/demo/icon.png', oldIcon)
        writeForgeJar(new File(staging, '26.4/forge/demo.jar'), 'demo_mod', '0.2.0', 'assets/demo/icon.png', forgeIcon)
        writeFabricJar(new File(staging, '26.4/fabric/demo.jar'), 'demo_mod', '0.2.0+26.4', 'assets/demo/icon.png', newestFabricIcon)

        File monorepoFile = writeJson(new File(root, 'monorepo.json'), [
            entries: [
                [
                    id        : 'demo_mod',
                    kind      : 'mods',
                    filePrefix: 'demo',
                    name      : 'Demo Mod',
                    summary   : 'Multi-version mod',
                    visible   : true
                ]
            ]
        ])
        File externalFile = writeJson(new File(root, 'external.json'), [entries: []])

        runTask(root, staging, monorepoFile, externalFile, outDir)

        assertArrayEquals(newestFabricIcon, new File(outDir, 'icon-demo_mod.png').bytes)
    }

    private static void runTask(File projectDir, File staging, File monorepoFile, File externalFile, File outDir) {
        def project = ProjectBuilder.builder().withProjectDir(projectDir).build()
        def task = project.tasks.register('testGenerateCatalog', GenerateCatalogTask) {
            it.stagingDir.set(staging)
            it.monorepoEntriesFile.set(monorepoFile)
            it.externalEntriesFile.set(externalFile)
            it.releaseRepository.set('Richasy/Rodel.MinecraftMods')
            it.releaseTag.set('v0.1.1-test')
            it.outputDir.set(outDir)
        }.get()
        task.generate()
    }

    private static File writeJson(File target, Map data) {
        target.parentFile.mkdirs()
        target.setText(JsonOutput.prettyPrint(JsonOutput.toJson(data)), 'UTF-8')
        return target
    }

    private static void writeFabricJar(File jarFile, String id, String version, String iconPath, byte[] iconBytes) {
        jarFile.parentFile.mkdirs()
        Map meta = [schemaVersion: 1, id: id, version: version, name: id]
        if (iconPath != null) {
            meta.icon = iconPath
        }
        new ZipOutputStream(new FileOutputStream(jarFile)).withCloseable { ZipOutputStream zos ->
            zos.putNextEntry(new ZipEntry('fabric.mod.json'))
            zos.write(JsonOutput.toJson(meta).getBytes(StandardCharsets.UTF_8))
            zos.closeEntry()
            if (iconPath != null && iconBytes != null) {
                zos.putNextEntry(new ZipEntry(iconPath))
                zos.write(iconBytes)
                zos.closeEntry()
            }
        }
    }

    private static void writeForgeJar(File jarFile, String id, String version, String iconPath, byte[] iconBytes) {
        jarFile.parentFile.mkdirs()
        String toml = """
modLoader="javafml"
[[mods]]
modId="${id}"
version="${version}"
displayName="${id}"
logoFile="${iconPath}"
""".trim()
        new ZipOutputStream(new FileOutputStream(jarFile)).withCloseable { ZipOutputStream zos ->
            zos.putNextEntry(new ZipEntry('META-INF/mods.toml'))
            zos.write(toml.getBytes(StandardCharsets.UTF_8))
            zos.closeEntry()
            if (iconPath != null && iconBytes != null) {
                zos.putNextEntry(new ZipEntry(iconPath))
                zos.write(iconBytes)
                zos.closeEntry()
            }
        }
    }
}
