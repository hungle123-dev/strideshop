import Link from 'next/link';

export default function NotFound() {
  return (
    <section className="mx-auto max-w-7xl px-4 py-24 text-center">
      <h1 className="font-heading text-4xl font-bold uppercase">Không tìm thấy trang</h1>
      <p className="mt-3 text-muted-foreground">Trang bạn tìm không tồn tại hoặc đã đổi địa chỉ.</p>
      <Link href="/" className="mt-6 inline-block underline">
        Về trang chủ
      </Link>
    </section>
  );
}
