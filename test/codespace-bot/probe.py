#!/usr/bin/env python3
import hashlib
import json
import socket
import struct
import sys
import uuid


def encode_varint(value):
    out = bytearray()
    value &= 0xFFFFFFFF
    while True:
        byte = value & 0x7F
        value >>= 7
        if value:
            out.append(byte | 0x80)
        else:
            out.append(byte)
            return bytes(out)


def encode_string(text):
    raw = text.encode("utf-8")
    return encode_varint(len(raw)) + raw


def make_packet(packet_id, payload):
    body = encode_varint(packet_id) + payload
    return encode_varint(len(body)) + body


def read_varint(sock):
    shift = 0
    result = 0
    while True:
        chunk = sock.recv(1)
        if not chunk:
            raise EOFError("connection closed")
        byte = chunk[0]
        result |= (byte & 0x7F) << shift
        if not (byte & 0x80):
            return result
        shift += 7
        if shift > 35:
            raise ValueError("varint too long")


def read_exact(sock, length):
    buf = bytearray()
    while len(buf) < length:
        chunk = sock.recv(length - len(buf))
        if not chunk:
            raise EOFError("connection closed")
        buf.extend(chunk)
    return bytes(buf)


def parse_varint_bytes(data, offset):
    shift = 0
    result = 0
    while True:
        if offset >= len(data):
            raise EOFError("truncated varint")
        byte = data[offset]
        offset += 1
        result |= (byte & 0x7F) << shift
        if not (byte & 0x80):
            return result, offset
        shift += 7


def offline_uuid(name):
    digest = bytearray(hashlib.md5(f"OfflinePlayer:{name}".encode("utf-8")).digest())
    digest[6] = (digest[6] & 0x0F) | 0x30
    digest[8] = (digest[8] & 0x3F) | 0x80
    return uuid.UUID(bytes=bytes(digest)).bytes


def probe(host, port, protocol, username, expect_text, timeout_s):
    with socket.create_connection((host, port), timeout=timeout_s) as sock:
        sock.settimeout(timeout_s)
        handshake = (
            encode_varint(protocol)
            + encode_string(host)
            + struct.pack(">H", port)
            + encode_varint(2)
        )
        login_start = encode_string(username) + offline_uuid(username)
        sock.sendall(make_packet(0x00, handshake))
        sock.sendall(make_packet(0x00, login_start))
        length = read_varint(sock)
        data = read_exact(sock, length)
        packet_id, offset = parse_varint_bytes(data, 0)
        if packet_id == 0x00:
            str_len, offset = parse_varint_bytes(data, offset)
            raw_reason = data[offset : offset + str_len].decode("utf-8", errors="replace")
            try:
                reason = json.dumps(json.loads(raw_reason))
            except ValueError:
                reason = raw_reason
            ok = not expect_text or expect_text in reason
            print(json.dumps({"status": "PASS" if ok else "FAIL", "packet": "disconnect", "reason": reason}))
            return 0 if ok else 1
        print(json.dumps({"status": "FAIL", "packet": packet_id, "detail": "expected disconnect"}))
        return 1


def main():
    args = sys.argv[1:]
    opts = {}
    for index in range(0, len(args), 2):
        opts[args[index].lstrip("-")] = args[index + 1]
    host = opts.get("host", "127.0.0.1")
    port = int(opts.get("port", "25565"))
    protocol = int(opts.get("protocol", "778"))
    username = opts.get("username", "ProbeUser")
    expect_text = opts.get("expect-text", "")
    timeout_s = float(opts.get("timeout", "20"))
    try:
        sys.exit(probe(host, port, protocol, username, expect_text, timeout_s))
    except Exception as error:
        print(json.dumps({"status": "FAIL", "error": str(error)}))
        sys.exit(1)


if __name__ == "__main__":
    main()
