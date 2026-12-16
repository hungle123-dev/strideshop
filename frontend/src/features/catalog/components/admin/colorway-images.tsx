'use client';

import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import Image from 'next/image';
import { useRef, useState } from 'react';
import { t } from '@/shared/i18n';
import { cn } from '@/shared/lib/utils';
import { Button } from '@/shared/ui/button';
import { adminCatalogApi, uploadImage } from '../../api/admin-catalog.client';
import { useEditProduct } from '../../hooks/use-product-editor';
import { IMAGE_TYPES, imageProblem, MAX_IMAGES, moved } from '../../lib/admin-product-schema';
import type { AdminColorway } from '../../lib/types';
import { Outcome } from './form-fields';

const p = t.staff.products;

/**
 * Ảnh của một phối màu. API nhận cả danh sách theo thứ tự (ADM-02), nên thêm, gỡ, đổi chỗ đều là gửi
 * danh sách mới và lưu ngay. Kéo thả chỉ dùng được bằng chuột; bàn phím và điện thoại dùng mũi tên.
 */
export function ColorwayImages({ colorway }: { colorway: AdminColorway }) {
  const { images } = colorway;
  const edit = useEditProduct();
  const picker = useRef<HTMLInputElement>(null);
  const [problem, setProblem] = useState<string>();
  const [dragged, setDragged] = useState<number | null>(null);

  const change = (next: string[]) => {
    setProblem(undefined);
    edit.run((version) => adminCatalogApi.changeImages(colorway.id, version, next));
  };
  const move = (from: number, to: number) => {
    if (from !== to) change(moved(images, from, to));
  };
  const upload = (files: File[]) => {
    const refused = imageProblem(files, images.length);
    setProblem(refused);
    if (refused || files.length === 0) return;
    edit.run(async (version) => {
      // gắn sau khi mọi ảnh đã lên; hỏng một ảnh thì phối màu giữ nguyên
      const added = await Promise.all(files.map(uploadImage));
      return adminCatalogApi.changeImages(colorway.id, version, [...images, ...added]);
    });
  };

  return (
    <section className="space-y-3">
      <h4 className="font-semibold">{p.images}</h4>
      {images.length === 0 ? (
        <p className="text-sm">{p.noImages}</p>
      ) : (
        <>
          <p className="text-xs text-muted-foreground">{p.imagesNote}</p>
          <ol className="flex flex-wrap gap-3" aria-busy={edit.saving}>
            {images.map((src, i) => (
              <li
                key={src}
                draggable={!edit.busy}
                onDragStart={(event) => {
                  event.dataTransfer.effectAllowed = 'move';
                  setDragged(i);
                }}
                onDragEnd={() => setDragged(null)}
                onDragOver={(event) => {
                  // chỉ nhận ảnh của chính phối màu này, không nhận file hay ảnh của màu khác
                  if (dragged !== null) event.preventDefault();
                }}
                onDrop={(event) => {
                  event.preventDefault();
                  if (dragged !== null && !edit.busy) move(dragged, i);
                  setDragged(null);
                }}
                className={cn(
                  'w-28 space-y-1 rounded-lg border p-1',
                  !edit.busy && 'cursor-grab',
                  dragged === i && 'opacity-40',
                )}
              >
                <div className="relative aspect-square overflow-hidden rounded-lg bg-muted">
                  <Image
                    src={src}
                    alt={p.imageNumber(i + 1)}
                    fill
                    sizes="112px"
                    draggable={false}
                    className="object-cover"
                  />
                </div>
                <div className="flex justify-between">
                  <IconButton
                    label={p.moveLeft(i + 1)}
                    disabled={edit.busy || i === 0}
                    onClick={() => move(i, i - 1)}
                  >
                    <ChevronLeft />
                  </IconButton>
                  <IconButton
                    label={p.removeImage(i + 1)}
                    disabled={edit.busy}
                    onClick={() => change(images.filter((image) => image !== src))}
                  >
                    <X />
                  </IconButton>
                  <IconButton
                    label={p.moveRight(i + 1)}
                    disabled={edit.busy || i === images.length - 1}
                    onClick={() => move(i, i + 1)}
                  >
                    <ChevronRight />
                  </IconButton>
                </div>
              </li>
            ))}
          </ol>
        </>
      )}
      <input
        ref={picker}
        type="file"
        multiple
        hidden
        accept={IMAGE_TYPES.join(',')}
        aria-label={`${p.addImages} ${colorway.code}`}
        onChange={(event) => {
          const files = [...(event.target.files ?? [])];
          event.target.value = ''; // chọn lại đúng file cũ vẫn phải báo
          upload(files);
        }}
      />
      <div className="flex flex-wrap items-center gap-3">
        <Button
          variant="outline"
          disabled={edit.busy || images.length >= MAX_IMAGES}
          onClick={() => picker.current?.click()}
        >
          {edit.saving ? p.saving : p.addImages}
        </Button>
        <span className="text-xs text-muted-foreground">{p.imageHint(MAX_IMAGES)}</span>
      </div>
      {problem ? (
        <p role="alert" className="text-sm text-destructive">
          {problem}
        </p>
      ) : (
        <Outcome error={edit.error} />
      )}
    </section>
  );
}

function IconButton({ label, ...props }: { label: string } & React.ComponentProps<typeof Button>) {
  return <Button variant="ghost" size="icon-sm" aria-label={label} {...props} />;
}
