'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { FormProvider, useForm } from 'react-hook-form';
import { TextField } from '@/shared/components/text-field';
import { badgeLabel, t } from '@/shared/i18n';
import { Button } from '@/shared/ui/button';
import { adminCatalogApi } from '../../api/admin-catalog.client';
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
  const [adding, setAdding] = useState(false);
  return (
    <section className="space-y-6">
      <h2 className="font-heading text-xl font-semibold uppercase">{p.colorways}</h2>
      {product.colorways.length === 0 && <p>{p.noColorways}</p>}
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

  return (
    <article aria-labelledby={title} className="space-y-6 rounded-lg border p-4 sm:p-6">
      <header className="space-y-2">
        <div className="flex flex-wrap items-center gap-3">
          <h3 id={title} className="text-lg font-semibold">
            {colorway.colorName} <span className="font-mono text-base">{colorway.code}</span>
          </h3>
          <span className="rounded-md bg-muted px-2 py-1 text-xs font-medium">
            {colorway.hidden ? p.hidden : p.shown}
          </span>
          <Button variant="outline" size="sm" disabled={visibility.busy} onClick={toggle}>
            {colorway.hidden ? p.showColorway : p.hideColorway}
          </Button>
        </div>
        <Outcome error={visibility.error} />
      </header>
      <FormProvider {...form}>
        <form noValidate onSubmit={(event) => void save(event)} className="max-w-3xl space-y-4">
          <DetailFields form={colorway.code} families={colorway.colorFamilies} />
          <div className="flex flex-wrap items-center gap-3">
            <Button type="submit" disabled={details.busy}>
              {details.saving ? p.saving : p.save}
            </Button>
            <Outcome error={details.error} saved={details.saved} />
          </div>
        </form>
      </FormProvider>
      <ColorwayImages colorway={colorway} />
      <ColorwaySizes colorway={colorway} />
    </article>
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
        className="max-w-3xl space-y-4 rounded-lg border p-4 sm:p-6"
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
