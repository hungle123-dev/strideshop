import pg from 'pg';
import { DATABASE } from '../scripts/stack.mjs';

/** Mở kết nối tới DB của E2E, chạy `work` rồi đóng. */
export async function withDb<T>(work: (db: pg.Client) => Promise<T>): Promise<T> {
  const db = new pg.Client(DATABASE);
  await db.connect();
  try {
    return await work(db);
  } finally {
    await db.end();
  }
}

/** Tồn kho của một SKU theo mã, ví dụ `AERO1-420`. */
export function stockOf(skuCode: string): Promise<{ onHand: number; reserved: number }> {
  return withDb(async (db) => {
    const { rows } = await db.query<{ on_hand: number; reserved: number }>(
      `SELECT i.on_hand, i.reserved FROM inventory.stock_item i
       JOIN catalog.sku s ON s.id = i.sku_id WHERE s.code = $1`,
      [skuCode],
    );
    if (rows.length !== 1) throw new Error(`No stock for SKU ${skuCode}`);
    return { onHand: rows[0].on_hand, reserved: rows[0].reserved };
  });
}
