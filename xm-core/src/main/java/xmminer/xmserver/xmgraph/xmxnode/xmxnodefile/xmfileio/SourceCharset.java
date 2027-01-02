package xmminer.xmserver.xmgraph.xmxnode.xmxnodefile.xmfileio;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 파일 X노드 원본 CSV의 문자 집합 판별(SPEC-20261223-file-data-encoding REQ-1, REQ-2, REQ-3, REQ-6).
 *
 * <p>원본 전체가 올바른 UTF-8이면 UTF-8, 아니면 CP949(MS949)로 풉니다(D-1). 판별은 파일 전체를 읽습니다(D-4).
 * CP949로도 올바르게 풀리지 않으면 stderr에 원본 경로와 경고를 한 줄 남기고, 풀 수 없는 바이트는 U+FFFD가 됩니다.
 * 첫 줄 앞의 UTF-8 BOM은 데이터로 다루지 않습니다(D-2).
 */
public final class SourceCharset {
    private static final Logger logger = LoggerFactory.getLogger(SourceCharset.class);

    /** 레거시 한국어 Windows의 기본 문자 집합입니다. jdk.charsets 모듈에 있습니다. */
    public static final Charset CP949 = Charset.forName("MS949");

    private static final char BOM = '﻿';

    private SourceCharset() {
    }

    /** 원본 전체를 엄격하게 검사해 UTF-8 또는 CP949를 돌려줍니다. */
    public static Charset detect(String filename) throws IOException {
        if (decodesStrictly(filename, StandardCharsets.UTF_8)) {
            return StandardCharsets.UTF_8;
        }
        if (!decodesStrictly(filename, CP949)) {
            logger.warn("WARNING: {} is neither valid UTF-8 nor CP949; undecodable bytes are replaced with U+FFFD.",
                    filename);
        }
        return CP949;
    }

    private static boolean decodesStrictly(String filename, Charset charset) throws IOException {
        try (InputStream in = new FileInputStream(filename);
                Reader r = new InputStreamReader(in, charset.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT))) {
            char[] buf = new char[8192];
            while (r.read(buf) != -1) {
                // 끝까지 읽기만 합니다.
            }
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }

    /** 판별한 문자 집합으로 원본을 엽니다. 첫 줄 앞의 BOM은 건너뜁니다. */
    public static BufferedReader open(String filename) throws IOException {
        Charset charset = detect(filename);
        BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(filename), charset));
        reader.mark(1);
        if (reader.read() != BOM) {
            reader.reset();
        }
        return reader;
    }

    /**
     * {@link RandomAccessFile#readLine()}이 바이트를 문자 하나씩(Latin-1)으로 돌려준 줄을 판별한 문자 집합으로 다시 풉니다.
     * 파일 첫 위치에서 읽은 줄이면 앞의 BOM을 지웁니다. 파일 끝이면 null입니다.
     */
    public static String readLine(RandomAccessFile file, Charset charset) throws IOException {
        long start = file.getFilePointer();
        String raw = file.readLine();
        if (raw == null) {
            return null;
        }
        String line = new String(raw.getBytes(StandardCharsets.ISO_8859_1), charset);
        if (start == 0 && !line.isEmpty() && line.charAt(0) == BOM) {
            line = line.substring(1);
        }
        return line;
    }
}
