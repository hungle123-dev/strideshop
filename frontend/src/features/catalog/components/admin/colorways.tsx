'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { ChevronDown } from 'lucide-react';
import Image from 'next/image';
import { useState } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { TextField } from '@/shared/components/text-field';
import { PriceTag } from '@/shared/components/price-tag';
import { badgeLabel, t } from '@/shared/i18n';
import { Badge } from '@/shared/ui/badge';
import { Button } from '@/shared/ui/button';
import { adminCatalogApi } from '../../api/admin-catalog.client';
import { useAdminStock } from '../../hooks/use-admin-products';
import { useEditProduct, useProductEditor } from '../../hooks/use-product-editor';
import {
  BADGES,
  COLOR_FAMILIES,
  colorwayFormOf,
  colorwayFormSchema,
  emptyColorwayForm,
  newColorwayFormSchema,
  toColorwayDetails,
  type ColorwayFormValues,
} from '../../lib/admin-product-schema';
import type { AdminColorway, EditColorwayRequest } from '../../lib/types';
import { ColorwayImages } from './colorway-images';
import { ColorwaySizes } from './colorway-sizes';
import { CheckboxGroup, Outcome } from './form-fields';

const p = t.staff.products;

export function Colorways() {
  const { product } = useProductEditor();
  // chưa có màu nào thì việc tiếp theo chắc chắn là thêm màu: mở sẵn form
  const [adding, setAdding] = useState(product.colorways.length === 0);
  return (
    <section className="space-y-4">
      <div>
        <h2 className="text-lg font-semibold">{p.colorways}</h2>
        <p className="mt-1 text-sm text-muted-foreground">{p.colorwaysIntro}</p>
      </div>
      {product.colorways.length === 0 && !adding && <p>{p.noColorways}</p>}
      {product.colorways.map((colorway) => (
        <ColorwayCard key={colorway.id} colorway={colorway} />
      ))}
      {adding ? (
        <NewColorway onClose={() => setAdding(false)} />
      ) : (
        <Button variant="outline" onClick={() => setAdding(true)}>
          {p.addColorway}
        </Button>
      )}
    </section>
  );
}

function ColorwayCard({ colorway }: { colorway: AdminColorway }) {
  const { product } = useProductEditor();
  const details = useEditProduct();
  const visibility = useEditProduct();
  const form = useForm({
    resolver: zodResolver(colorwayFormSchema),
    defaultValues: colorwayFormOf(colorway),
  });
  const save = form.handleSubmit((values) =>
    details.run(
      (version) =>
        adminCatalogApi.editColorway(colorway.id, {
          ...toColorwayDetails(values),
          hidden: colorway.hidden,
          version,
        }),
      {
        onSuccess: ({ colorways }) => {
          const saved = colorways.find(({ id }) => id === colorway.id);
          if (saved) form.reset(colorwayFormOf(saved));
        },
      },
    ),
  );
  // API sửa cả phối màu một lần: ẩn/hiện thì gửi kèm thông tin ĐÃ LƯU, không gửi chữ đang gõ dở
  const toggle = () =>
    visibility.run((version) =>
      adminCatalogApi.editColorway(colorway.id, {
        ...savedDetails(colorway),
        hidden: !colorway.hidden,
        version,
      }),
    );
  const title = `colorway-${colorway.id}`;
  // mở sẵn màu còn thiếu ảnh hay size, và khi chỉ có một màu; nhiều màu thì thu gọn để dễ tìm
  const [open, setOpen] = useState(
    product.colorways.length === 1 || colorway.images.length === 0 || colorway.skus.length === 0,
  );

  return (
    <article aria-labelledby={title} className="panel">
      <details
        open={open}
        onToggle={(event) => setOpen(event.currentTarget.open)}
        className="group"
      >
        <summary className="flex cursor-pointer list-none flex-wrap items-center gap-x-4 gap-y-2">
          <ColorwaySummary colorway={colorway} titleId={title} />
          <ChevronDown
            aria-hidden
            className="ml-auto size-5 transition-transform group-open:rotate-180"
          />
        </summary>
        <div className="mt-5 space-y-6 divide-y [&>*:not(:last-child)]:pb-6">
          <ColorwayImages colorway={colorway} />
          <ColorwaySizes colorway={colorway} />
          <section className="space-y-3">
            <h4 className="font-semibold">{p.colorwayDetails}</h4>
            <FormProvider {...form}>
              <form
                noValidate
                onSubmit={(event) => void save(event)}
                className="max-w-3xl space-y-4"
              >
                <DetailFields form={colorway.code} families={colorway.colorFamilies} />
                <div className="flex flex-wrap items-center gap-3">
                  <Button type="submit" disabled={details.busy}>
                    {details.saving ? p.saving : p.saveColorway}
                  </Button>
                  <Outcome error={details.error} saved={details.saved} warnUnsaved />
                </div>
              </form>
            </FormProvider>
          </section>
          <div className="space-y-2">
            <Button variant="outline" disabled={visibility.busy} onClick={toggle}>
              {colorway.hidden ? p.showColorway : p.hideColorway}
            </Button>
            <Outcome error={visibility.error} />
          </div>
        </div>
      </details>
    </article>
  );
}

/** Dòng tóm tắt lúc thu gọn: đủ để biết màu nào, giá bao nhiêu, còn hàng không, thiếu gì. */
function ColorwaySummary({ colorway, titleId }: { colorway: AdminColorway; titleId: string }) {
  const { product } = useProductEditor();
  const stock = useAdminStock(product.id);
  const ids = new Set(colorway.skus.map(({ id }) => id));
  const available = stock.data
    ?.filter(({ skuId }) => ids.has(skuId))
    .reduce((sum, row) => sum + row.available, 0);
  const missing = [
    colorway.images.length === 0 && p.needsImages,
    colorway.skus.length === 0 && p.needsSizes,
  ].filter((note) => note !== false);

  return (
    <>
      <div className="relative size-14 shrink-0 overflow-hidden rounded-lg bg-muted">
        {colorway.images[0] && (
          <Image src={colorway.images[0]} alt="" fill sizes="56px" className="object-cover" />
        )}
      </div>
      <div className="space-y-0.5">
        <h3 id={titleId} className="font-semibold">
          {colorway.colorName}{' '}
          <span className="text-sm font-normal text-muted-foreground">{colorway.code}</span>
        </h3>
        <p className="text-sm text-muted-foreground">
          {p.colorwayStock(colorway.skus.length, available)}
        </p>
      </div>
      <PriceTag
        price={{ list: colorway.listPrice, sale: colorway.salePrice, discountPercent: null }}
        className="text-sm"
      />
      <Badge tone={colorway.hidden ? 'neutral' : 'done'}>
        {colorway.hidden ? p.hidden : p.shown}
      </Badge>
      {missing.map((note) => (
        <Badge key={note} tone="waiting">
          {note}
        </Badge>
      ))}
    </>
  );
}

function savedDetails(colorway: AdminColorway): Omit<EditColorwayRequest, 'version' | 'hidden'> {
  return {
    colorName: colorway.colorName,
    colorFamilies: colorway.colorFamilies,
    listPrice: colorway.listPrice,
    salePrice: colorway.salePrice,
    badges: colorway.badges.filter((badge) => badge !== 'NEW'),
  };
}

function NewColorway({ onClose }: { onClose: () => void }) {
  const { product } = useProductEditor();
  const add = useEditProduct();
  const form = useForm<ColorwayFormValues, unknown, ColorwayFormValues>({
    resolver: zodResolver(newColorwayFormSchema),
    defaultValues: emptyColorwayForm,
  });
  const save = form.handleSubmit((values) =>
    add.run(
      (version) =>
        adminCatalogApi.addColorway(product.id, {
          ...toColorwayDetails(values),
          code: values.code,
          version,
        }),
      { onSuccess: onClose },
    ),
  );
  return (
    <FormProvider {...form}>
      <form
        noValidate
        aria-label={p.newColorway}
        onSubmit={(event) => void save(event)}
        className="max-w-3xl space-y-4 panel"
      >
        <h3 className="text-lg font-semibold">{p.newColorway}</h3>
        {product.status === 'PUBLISHED' && <p className="text-sm">{p.newColorwayHiddenNote}</p>}
        <TextField
          form="new"
          name="code"
          label={p.code}
          hint={p.codeHint}
          maxLength={12}
          autoComplete="off"
          className="uppercase"
        />
        <DetailFields form="new" families={[]} />
        <div className="flex flex-wrap items-center gap-3">
          <Button type="submit" disabled={add.busy}>
            {add.saving ? p.saving : p.addColorway}
          </Button>
          <Button type="button" variant="ghost" disabled={add.saving} onClick={onClose}>
            {p.cancel}
          </Button>
          <Outcome error={add.error} />
        </div>
      </form>
    </FormProvider>
  );
}

const familyLabels = t.listing.facetValues.color;

/** `families`: nhóm màu đang có. Nhóm ngoài danh sách vẫn phải hiện, nếu không lưu lại là mất nó. */
function DetailFields({ form, families }: { form: string; families: string[] }) {
  const choices = [...new Set([...COLOR_FAMILIES, ...families])];
  return (
    <>
      <TextField
        form={form}
        name="colorName"
        label={p.colorName}
        maxLength={100}
        autoComplete="off"
      />
      <CheckboxGroup
        form={form}
        name="colorFamilies"
        label={p.colorFamilies}
        options={choices.map((value) => ({ value, label: familyLabels[value] ?? value }))}
      />
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField
          form={form}
          name="listPrice"
          label={p.listPrice}
          inputMode="numeric"
          autoComplete="off"
        />
        <TextField
          form={form}
          name="salePrice"
          label={p.salePrice}
          hint={p.salePriceHint}
          inputMode="numeric"
          autoComplete="off"
        />
      </div>
      <CheckboxGroup
        form={form}
        name="badges"
        label={p.badges}
        hint={p.badgesHint}
        options={BADGES.map((value) => ({ value, label: badgeLabel(value) }))}
      />
    </>
  );
}
