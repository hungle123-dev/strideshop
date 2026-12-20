import Image from 'next/image';

export function EntryLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="grid items-stretch lg:grid-cols-2">
      <div className="relative hidden min-h-[min(65vh,42rem)] lg:block">
        <Image src="/home/runner.webp" alt="" fill sizes="50vw" className="object-cover" />
      </div>
      <div className="mx-auto w-full max-w-xl self-center px-4 py-10 sm:px-8 lg:py-14">
        {children}
      </div>
    </div>
  );
}
