'use client';

import {
  useMutation,
  useMutationState,
  useQuery,
  useQueryClient,
  type Mutation,
} from '@tanstack/react-query';
import { Heart } from 'lucide-react';
import Link from 'next/link';
import { createContext, use, useEffect, type ReactNode } from 'react';
import { toast } from 'sonner';
import { useSession } from '@/features/identity';
import { t } from '@/shared/i18n';
import { accountId } from '@/shared/lib/session';
import { routes } from '@/shared/lib/routes';
import { cn } from '@/shared/lib/utils';
import { readWishlist, saveFavourite } from '../api/wishlist.client';
import { guestWishlist, storeGuestWishlist, WISHLIST_KEY } from '../lib/guest-wishlist';

interface WishlistState {
  codes?: string[];
  failed: boolean;
  retry: () => void;
  toggle: (code: string) => void;
}

const WishlistContext = createContext<WishlistState | null>(null);
const w = t.wishlist;

type Change = { code: string; saved: boolean; user: string };
const changeOf = (mutation: Mutation) => mutation.state.variables as Change;

function changed(codes: string[], code: string, saved: boolean) {
  const others = codes.filter((item) => item !== code);
  return saved ? [code, ...others] : others;
}

/** Một lần đọc cho cả header, các thẻ sản phẩm và PDP. Tách cache theo chủ danh sách. */
export function WishlistProvider({ children }: { children: ReactNode }) {
  const session = useSession();
  const owner = accountId(session);
  const client = useQueryClient();
  const key = ['wishlist', owner] as const;
  const list = useQuery({
    queryKey: key,
    enabled: session.status !== 'unknown',
    queryFn: ({ signal }) => (owner ? readWishlist(signal) : guestWishlist()),
    staleTime: 0,
    gcTime: 0,
  });

  useEffect(() => {
    if (owner) return;
    const sync = (e: StorageEvent) => {
      if (e.key === WISHLIST_KEY || e.key === null)
        void client.invalidateQueries({ queryKey: ['wishlist', null] });
    };
    window.addEventListener('storage', sync);
    return () => window.removeEventListener('storage', sync);
  }, [client, owner]);

  // Cache chỉ giữ dữ liệu đã xác nhận. Lượt đang chờ chỉ đổi giao diện, nên nếu mất
  // mạng cả khi ghi lẫn khi đọc lại thì trạng thái cũ vẫn còn.
  const filters = { mutationKey: key, status: 'pending' } as const;
  const pending = useMutationState({ filters, select: changeOf });
  const codes =
    list.data &&
    pending.reduce(
      (items, item) => (item.user === owner ? changed(items, item.code, item.saved) : items),
      list.data,
    );

  // Xếp hàng các lần bấm. Mỗi lần gửi trạng thái đích, không yêu cầu server đảo trạng thái.
  const write = useMutation({
    mutationKey: key,
    scope: { id: 'wishlist' },
    mutationFn: async ({ code, saved, user }: Change) => {
      if (accountId() !== user) return;
      await saveFavourite(code, saved);
    },
    onSuccess: (_, { user, code, saved }) => {
      if (accountId() === user)
        client.setQueryData<string[]>(
          ['wishlist', user],
          (items) => items && changed(items, code, saved),
        );
    },
    onError: () => toast.error(w.saveFailed),
    onSettled: (_result, _error, { user }) => {
      const queryKey = ['wishlist', user];
      if (client.isMutating({ mutationKey: queryKey }) === 1) {
        void client.invalidateQueries({ queryKey });
      }
    },
  });

  function toggle(code: string) {
    if (!list.data || session.status === 'unknown' || accountId() !== owner) return;
    void client.cancelQueries({ queryKey: key });
    if (owner) {
      // Lần bấm trước có thể chưa kịp render.
      const last = client
        .getMutationCache()
        .findAll(filters)
        .map(changeOf)
        .findLast((item) => item.code === code);
      const stored = client.getQueryData<string[]>(key) ?? list.data;
      write.mutate({ code, saved: !(last?.saved ?? stored.includes(code)), user: owner });
      return;
    }
    try {
      const stored = guestWishlist();
      const next = changed(stored, code, !stored.includes(code));
      storeGuestWishlist(next);
      client.setQueryData(key, next);
    } catch {
      toast.error(w.saveFailed);
    }
  }

  return (
    <WishlistContext
      value={{ codes, failed: list.isError, retry: () => void list.refetch(), toggle }}
    >
      {children}
    </WishlistContext>
  );
}

export function useWishlist() {
  const value = use(WishlistContext);
  if (!value) throw new Error('Missing WishlistProvider');
  return value;
}

export function WishlistLink() {
  const count = useWishlist().codes?.length ?? 0;
  return (
    <Link
      prefetch={false}
      href={routes.wishlist}
      aria-label={w.label(count)}
      className="relative inline-flex size-10 shrink-0 items-center justify-center rounded-full hover:bg-muted"
    >
      <Heart className="size-5" aria-hidden />
      {count > 0 && (
        <span
          aria-hidden
          className="absolute -top-0.5 left-5 min-w-5 rounded-full bg-foreground px-1 text-center text-xs leading-5 font-semibold text-background"
        >
          {count > 99 ? '99+' : count}
        </span>
      )}
    </Link>
  );
}

export function WishlistButton({
  code,
  name,
  className,
}: {
  code: string;
  name: string;
  className?: string;
}) {
  const list = useWishlist();
  const saved = list.codes?.includes(code) ?? false;
  const label = list.failed && !list.codes ? w.retry : w.toggle(name, code);
  return (
    <button
      type="button"
      aria-pressed={saved}
      aria-label={label}
      title={label}
      disabled={!list.codes && !list.failed}
      onClick={() => (list.codes ? list.toggle(code) : list.retry())}
      className={cn(
        'inline-flex size-10 shrink-0 items-center justify-center rounded-full border bg-background text-foreground transition-colors hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring disabled:opacity-50',
        className,
      )}
    >
      <Heart aria-hidden className={cn('size-5', saved && 'fill-current text-sale')} />
    </button>
  );
}
