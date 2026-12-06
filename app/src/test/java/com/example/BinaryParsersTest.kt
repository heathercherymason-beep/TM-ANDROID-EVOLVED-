package com.example

import android.net.Uri
import com.example.scanner.BinaryParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class BinaryParsersTest {

    @Test
    fun parsePeChannel_detectsPe32PlusX64AndUe4Imports() {
        val tempFile = File.createTempFile("test_medium", ".exe")
        try {
            val buf = ByteBuffer.allocate(2048).order(ByteOrder.LITTLE_ENDIAN)
            buf.putShort(0, 0x5A4D.toShort())
            buf.putInt(0x3C, 0x80)
            buf.putInt(0x80, 0x00004550)
            buf.putShort(0x84, 0x8664.toShort())
            buf.putShort(0x86, 5.toShort())
            buf.putShort(0x94, 240.toShort())
            buf.putShort(0x98, 0x020B.toShort())
            buf.putShort(0xDC, 2.toShort())

            val payloadStr = "++UE4+Release-4.25 d3d12.dll dxgi.dll XAudio2_9.dll steam_api64.dll"
            buf.position(512)
            buf.put(payloadStr.toByteArray(Charsets.US_ASCII))
            tempFile.writeBytes(buf.array())

            val result = FileInputStream(tempFile).use { fis ->
                BinaryParsers.parsePeChannel(
                    channel = fis.channel,
                    fileName = "Medium-Win64-Shipping.exe",
                    relativePath = "Medium/Binaries/Win64/Medium-Win64-Shipping.exe",
                    reportedSize = tempFile.length()
                )
            }

            assertTrue(result.isValidPe)
            assertEquals("PE32+ (64-bit)", result.peFormat)
            assertEquals("x86-64 (AMD64)", result.machineArch)
            assertEquals("Windows GUI", result.subsystem)
            assertTrue(result.detectedUeVersion?.contains("4.25") == true)
            assertTrue(result.graphicsApis.contains("d3d12.dll"))
            assertTrue(result.audioMiddleware.contains("XAudio2_9.dll"))
            assertTrue(result.drmOrOnlineSdks.contains("steam_api64.dll"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun parseUePakChannel_detectsMagicVersionAndOodle() {
        val tempFile = File.createTempFile("pakchunk0", ".pak")
        try {
            val buf = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN)
            buf.put(199, 0.toByte())
            buf.putInt(200, 0x5A6F12E1)
            buf.putInt(204, 9)
            buf.putLong(208, 1024L)
            buf.putLong(216, 4096L)
            buf.position(224)
            buf.put("Oodle".toByteArray(Charsets.US_ASCII))
            tempFile.writeBytes(buf.array())

            val result = FileInputStream(tempFile).use { fis ->
                BinaryParsers.parseUePakChannel(
                    channel = fis.channel,
                    fileName = "pakchunk0-WindowsNoEditor.pak",
                    relativePath = "Medium/Content/Paks/pakchunk0-WindowsNoEditor.pak",
                    reportedSize = tempFile.length()
                )
            }

            assertTrue(result.hasValidMagic)
            assertEquals(9, result.pakVersion)
            assertEquals(1024L, result.indexOffset)
            assertEquals(4096L, result.indexSize)
            assertEquals(false, result.encryptedIndex)
            assertTrue(result.compressionMethods.contains("Oodle"))
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun parseGvasStream_detectsUe4EngineVersionAndClass() {
        val buf = ByteBuffer.allocate(128).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(0x53415647)
        buf.putInt(2)
        buf.putInt(518)
        buf.putShort(4)
        buf.putShort(25)
        buf.putShort(4)
        buf.putInt(14469661)
        val branch = "++UE4+Release-4.25\u0000".toByteArray(Charsets.UTF_8)
        buf.putInt(branch.size)
        buf.put(branch)
        buf.putInt(0)
        val cls = "/Script/Medium.MediumSaveGame\u0000".toByteArray(Charsets.UTF_8)
        buf.putInt(cls.size)
        buf.put(cls)

        val bytes = buf.array().copyOf(buf.position())
        val result = BinaryParsers.parseGvasStream(
            input = ByteArrayInputStream(bytes),
            uri = null,
            fileName = "Slot1.sav",
            relativePath = "Saved/SaveGames/Slot1.sav",
            reportedSize = bytes.size.toLong()
        )

        assertTrue(result.isGvas)
        assertEquals(2, result.saveGameVersion)
        assertTrue(result.engineVersionString?.contains("4.25.4") == true)
        assertEquals("/Script/Medium.MediumSaveGame", result.saveClassName)
    }
}
