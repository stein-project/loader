/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Copyright (c) 2026 Breno Xavier
 */

package dev.xavier.stein.loader.discord;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The local connection to the Discord app, as Discord documents it for Rich Presence: a named pipe
 * on Windows ({@code \\.\pipe\discord-ipc-N}) and a Unix socket elsewhere, carrying frames of an
 * opcode, a length (both little-endian 32-bit) and a JSON body. Nothing goes over the internet from
 * here: the Discord app on the same computer shows the activity.
 *
 * <p>Blocking: used only by the presence's own thread, never the game's.
 */
final class DiscordIpc implements Closeable {

    private static final int HANDSHAKE = 0;
    private static final int FRAME = 1;
    private static final int CLOSE = 2;

    /** Discord numbers its pipes from 0; more than one app (stable, canary) takes the next ones. */
    private static final int PIPES = 10;

    /** A reply larger than this is not Discord's: the connection is dropped. */
    private static final int MAX_FRAME = 1 << 20;

    private final Pipe pipe;
    private int nonce;

    private DiscordIpc(Pipe pipe) {
        this.pipe = pipe;
    }

    /**
     * Connects to the first Discord app found and introduces the application.
     *
     * @throws IOException when no Discord app is running or it refused the application id
     */
    static DiscordIpc connect(String applicationId) throws IOException {
        IOException last = null;
        for (String path : candidates()) {
            Pipe pipe;
            try {
                pipe = Pipe.open(path);
            } catch (IOException e) {
                last = e;
                continue;
            }
            DiscordIpc ipc = new DiscordIpc(pipe);
            try {
                JsonObject hello = new JsonObject();
                hello.addProperty("v", 1);
                hello.addProperty("client_id", applicationId);
                ipc.send(HANDSHAKE, hello);
                ipc.expectReply();
                return ipc;
            } catch (IOException e) {
                ipc.close();
                throw e; // a Discord app answered and refused: the next pipe would say the same
            }
        }
        throw last != null ? last : new IOException("no Discord app found");
    }

    /** Shows this activity on the player's profile (null clears it). */
    void setActivity(JsonObject activity, long pid) throws IOException {
        JsonObject args = new JsonObject();
        args.addProperty("pid", pid);
        if (activity != null) {
            args.add("activity", activity);
        }
        JsonObject command = new JsonObject();
        command.addProperty("cmd", "SET_ACTIVITY");
        command.add("args", args);
        command.addProperty("nonce", Integer.toString(++nonce));
        send(FRAME, command);
        expectReply();
    }

    @Override
    public void close() {
        try {
            pipe.close();
        } catch (IOException ignored) {
            // closing a pipe Discord already closed
        }
    }

    private void send(int opcode, JsonObject body) throws IOException {
        byte[] json = body.toString().getBytes(StandardCharsets.UTF_8);
        ByteBuffer frame = ByteBuffer.allocate(8 + json.length).order(ByteOrder.LITTLE_ENDIAN);
        frame.putInt(opcode).putInt(json.length).put(json);
        pipe.write(frame.array());
    }

    /** Reads Discord's answer; an error or a closing frame becomes an exception. */
    private void expectReply() throws IOException {
        byte[] head = new byte[8];
        pipe.readFully(head);
        ByteBuffer h = ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);
        int opcode = h.getInt();
        int length = h.getInt();
        if (length < 0 || length > MAX_FRAME) {
            throw new IOException("unexpected reply from Discord (" + length + " bytes)");
        }
        byte[] body = new byte[length];
        pipe.readFully(body);
        String text = new String(body, StandardCharsets.UTF_8);
        if (opcode == CLOSE) {
            throw new IOException("Discord closed the connection: " + text);
        }
        JsonElement reply = new JsonParser().parse(text);
        if (reply.isJsonObject()) {
            JsonElement evt = reply.getAsJsonObject().get("evt");
            if (evt != null && evt.isJsonPrimitive() && "ERROR".equals(evt.getAsString())) {
                throw new IOException("Discord refused it: " + text);
            }
        }
    }

    /** Where Discord may be listening, in order. */
    private static List<String> candidates() {
        List<String> out = new ArrayList<>();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            for (int i = 0; i < PIPES; i++) {
                out.add("\\\\.\\pipe\\discord-ipc-" + i);
            }
            return out;
        }
        // The runtime folder, then the temporary ones; Flatpak and Snap installs keep their socket
        // in a folder of their own inside it.
        List<String> roots = new ArrayList<>();
        for (String env : new String[] {"XDG_RUNTIME_DIR", "TMPDIR", "TMP", "TEMP"}) {
            String v = System.getenv(env);
            if (v != null && !v.isEmpty() && !roots.contains(v)) {
                roots.add(v);
            }
        }
        roots.add("/tmp");
        String[] subs = {"", "app/com.discordapp.Discord/", "snap.discord/"};
        for (int i = 0; i < PIPES; i++) {
            for (String root : roots) {
                for (String sub : subs) {
                    String path = new File(new File(root, sub), "discord-ipc-" + i).getPath();
                    if (new File(path).exists()) {
                        out.add(path);
                    }
                }
            }
        }
        return out;
    }

    /** A byte stream to Discord: a named pipe on Windows, a Unix socket elsewhere. */
    private interface Pipe extends Closeable {

        void write(byte[] data) throws IOException;

        void readFully(byte[] into) throws IOException;

        static Pipe open(String path) throws IOException {
            return path.startsWith("\\\\") ? new WindowsPipe(path) : new UnixPipe(path);
        }
    }

    private static final class WindowsPipe implements Pipe {
        private final RandomAccessFile file;

        WindowsPipe(String path) throws IOException {
            file = new RandomAccessFile(path, "rw");
        }

        @Override
        public void write(byte[] data) throws IOException {
            file.write(data);
        }

        @Override
        public void readFully(byte[] into) throws IOException {
            file.readFully(into);
        }

        @Override
        public void close() throws IOException {
            file.close();
        }
    }

    private static final class UnixPipe implements Pipe {
        private final SocketChannel channel;

        UnixPipe(String path) throws IOException {
            channel = SocketChannel.open(StandardProtocolFamily.UNIX);
            try {
                channel.connect(UnixDomainSocketAddress.of(path));
            } catch (IOException e) {
                channel.close();
                throw e;
            }
        }

        @Override
        public void write(byte[] data) throws IOException {
            ByteBuffer b = ByteBuffer.wrap(data);
            while (b.hasRemaining()) {
                channel.write(b);
            }
        }

        @Override
        public void readFully(byte[] into) throws IOException {
            ByteBuffer b = ByteBuffer.wrap(into);
            while (b.hasRemaining()) {
                if (channel.read(b) < 0) {
                    throw new IOException("Discord closed the connection");
                }
            }
        }

        @Override
        public void close() throws IOException {
            channel.close();
        }
    }
}
