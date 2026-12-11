/**
 * In JSON-LD vào trang (cách Next.js khuyên dùng). `<` được thoát để chuỗi trong dữ liệu (tên, mô tả)
 * không đóng được thẻ `<script>`.
 */
export function JsonLd({ data }: { data: object }) {
  return (
    <script
      type="application/ld+json"
      dangerouslySetInnerHTML={{ __html: JSON.stringify(data).replace(/</g, '\\u003c') }}
    />
  );
}
