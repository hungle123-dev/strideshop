import { crc32, deflateSync } from 'node:zlib';

/**
 * Ảnh PNG thật, một màu, để admin tải lên: backend đọc nội dung file để nhận ra loại ảnh, Next giải mã
 * để thu nhỏ. Không dùng ảnh 1×1: trình duyệt chia cỡ theo `srcset` rồi báo `naturalWidth` bằng 0, không
 * phân biệt được với ảnh hỏng.
 */
export function png([red, green, blue]: [number, number, number], size = 400): Buffer {
  const header = Buffer.alloc(13);
  header.writeUInt32BE(size, 0);
  header.writeUInt32BE(size, 4);
  header.set([8, 2], 8); // 8 bit mỗi kênh, RGB
  const row = Buffer.concat([
    Buffer.from([0]), // mỗi dòng mở đầu bằng kiểu lọc, 0 là không lọc
    Buffer.alloc(size * 3, Buffer.from([red, green, blue])),
  ]);
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(Buffer.concat(Array<Buffer>(size).fill(row)))),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

function chunk(type: string, data: Buffer): Buffer {
  const body = Buffer.concat([Buffer.from(type), data]);
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length);
  const checksum = Buffer.alloc(4);
  checksum.writeUInt32BE(crc32(body));
  return Buffer.concat([length, body, checksum]);
}
