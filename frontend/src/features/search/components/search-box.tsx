'use client';

import { Search } from 'lucide-react';
import Image from 'next/image';
import { useRouter } from 'next/navigation';
import { useId, useState, type FormEvent, type KeyboardEvent } from 'react';
import { PriceTag } from '@/shared/components/price-tag';
import { t } from '@/shared/i18n';
import { routes } from '@/shared/lib/routes';
import { cn } from '@/shared/lib/utils';
import { useSuggestions } from '../hooks/use-suggestions';
import { MAX_QUERY_LENGTH } from '../lib/search-config';
import type { ProductSuggestion } from '../lib/types';

/**
 * Ô tìm kiếm ở header (SRCH-03, FR-SRCH-07), theo mẫu combobox của WAI-ARIA APG ("list
 * autocomplete"): con trỏ luôn ở ô nhập, gợi ý đang chọn báo qua `aria-activedescendant`.
 *
 * - ↓/↑ chọn gợi ý (đi vòng), Enter mở gợi ý đang chọn; chưa chọn gì thì Enter tìm cả chữ (WEB-17).
 * - Esc đóng danh sách; đóng rồi Esc lần nữa thì xóa chữ. Rời ô (Tab, bấm ra ngoài) thì đóng.
 * - Gợi ý là `option` chứ không phải link: mẫu listbox không cho phần tử bấm được bên trong.
 *   `onMouseDown` chặn mặc định để ô nhập không mất focus trước khi `onClick` kịp chạy.
 * - Số gợi ý đọc cho trình đọc màn hình qua vùng `role="status"`.
 */
export function SearchBox({ className }: { className?: string }) {
  const router = useRouter();
  const id = useId();
  const listId = `${id}-list`;
  const [text, setText] = useState('');
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const { q, enabled, suggestions, settled } = useSuggestions(text);

  const count = suggestions.length;
  // danh sách vừa đổi mà chỗ đang chọn không còn: coi như chưa chọn
  const activeIndex = active < count ? active : -1;
  const showList = open && enabled && count > 0;
  const showNone = open && settled && count === 0;
  const optionId = (index: number) => `${id}-option-${index}`;

  function close() {
    setOpen(false);
    setActive(-1);
  }

  function openSuggestion(suggestion: ProductSuggestion) {
    close();
    router.push(routes.product(suggestion.productSlug, suggestion.colorwayCode));
  }

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const typed = text.trim();
    if (!typed) return;
    close();
    router.push(routes.search(typed));
  }

  function onKeyDown(event: KeyboardEvent<HTMLInputElement>) {
    switch (event.key) {
      case 'ArrowDown':
        event.preventDefault();
        setOpen(true);
        if (count > 0) setActive(activeIndex + 1 >= count ? 0 : activeIndex + 1);
        break;
      case 'ArrowUp':
        event.preventDefault();
        setOpen(true);
        if (count > 0) setActive(activeIndex <= 0 ? count - 1 : activeIndex - 1);
        break;
      case 'Enter':
        if (showList && activeIndex >= 0) {
          event.preventDefault();
          openSuggestion(suggestions[activeIndex]);
        }
        break; // không chọn gì: để form gửi
      case 'Escape':
        if (showList || showNone) close();
        else if (text) setText('');
        else event.currentTarget.blur();
        break;
    }
  }

  return (
    <form role="search" onSubmit={onSubmit} className={cn('relative', className)}>
      <label htmlFor={`${id}-input`} className="sr-only">
        {t.searchBox.label}
      </label>
      <input
        id={`${id}-input`}
        type="search"
        name="q"
        role="combobox"
        aria-autocomplete="list"
        aria-expanded={showList}
        aria-controls={listId}
        aria-activedescendant={showList && activeIndex >= 0 ? optionId(activeIndex) : undefined}
        autoComplete="off"
        enterKeyHint="search"
        maxLength={MAX_QUERY_LENGTH}
        placeholder={t.searchBox.placeholder}
        value={text}
        onChange={(event) => {
          setText(event.target.value);
          setOpen(true);
          setActive(-1);
        }}
        onFocus={() => setOpen(true)}
        onBlur={close}
        onKeyDown={onKeyDown}
        className="h-10 w-full rounded-sm border-0 bg-muted pr-11 pl-4 text-base outline-none placeholder:text-muted-foreground focus-visible:ring-3 focus-visible:ring-ring/50 md:text-sm [&::-webkit-search-cancel-button]:hidden"
      />
      <button
        type="submit"
        aria-label={t.searchBox.submit}
        className="absolute top-0 right-0 inline-flex size-10 items-center justify-center rounded-full hover:bg-background/60 focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none"
      >
        <Search className="size-5" />
      </button>

      <ul
        id={listId}
        role="listbox"
        aria-label={t.searchBox.suggestions}
        hidden={!showList}
        className="absolute inset-x-0 top-full z-50 mt-2 max-h-[70vh] overflow-y-auto rounded-2xl border bg-background p-2 shadow-lg md:-left-16"
      >
        {showList &&
          suggestions.map((suggestion, index) => (
            <li
              key={suggestion.colorwayCode}
              id={optionId(index)}
              role="option"
              aria-selected={index === activeIndex}
              onMouseDown={(event) => event.preventDefault()}
              onMouseEnter={() => setActive(index)}
              onClick={() => openSuggestion(suggestion)}
              className="flex cursor-pointer items-center gap-3 rounded-xl p-2 aria-selected:bg-muted"
            >
              <span className="relative size-12 shrink-0 overflow-hidden rounded-lg bg-muted">
                {suggestion.imageUrl && (
                  <Image
                    src={suggestion.imageUrl}
                    alt=""
                    fill
                    sizes="48px"
                    className="object-cover"
                  />
                )}
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-medium">{suggestion.name}</span>
                <span className="block truncate text-sm text-muted-foreground">
                  {suggestion.colorName}
                </span>
              </span>
              <PriceTag price={suggestion.price} className="shrink-0 text-sm" />
            </li>
          ))}
      </ul>
      {showNone && (
        <p className="absolute inset-x-0 top-full z-50 mt-2 rounded-2xl border bg-background p-4 text-sm text-muted-foreground shadow-lg md:-left-16">
          {t.searchBox.none(q)}
        </p>
      )}
      <p role="status" className="sr-only">
        {showList || showNone ? t.searchBox.count(count) : ''}
      </p>
    </form>
  );
}
