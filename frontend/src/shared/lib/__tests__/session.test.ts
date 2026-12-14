import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

/**
 * Server giả có luật xoay vòng như `Session.use` ở backend: mỗi refresh token đổi được một lần, gửi
 * lại cái đã dùng trong 10 giây thì 409. Cookie là biến chung, như cookie chung của mọi tab.
 */
class FakeServer {
  refreshCookie = '';
  accounts: Record<string, string> = {};
  valid = new Set<string>();
  used = new Set<string>();
  refreshes = 0;
  loginCount = 0;
  requests: { path: string; token: string | null }[] = [];
  /** Chặn câu trả lời của /auth/refresh để dựng cảnh "đang đổi dở". */
  gate: Promise<void> = Promise.resolve();
  refreshFailure: (() => Response) | null = null;

  openSession(account = 'an') {
    this.refreshCookie = `${account}-R${++this.loginCount}`;
    document.cookie = 'signed_in=1; path=/';
  }

  endSession() {
    this.refreshCookie = '';
    document.cookie = 'signed_in=; path=/; max-age=0';
  }

  expireAccessTokens() {
    this.valid.clear();
  }

  fetch = async (url: string, init: RequestInit = {}): Promise<Response> => {
    const path = url.replace('/api/v1', '');
    const token = new Headers(init.headers).get('Authorization')?.replace('Bearer ', '') ?? null;
    this.requests.push({ path, token });

    if (path === '/auth/login') {
      this.openSession(JSON.parse(String(init.body)).email);
      return this.signedIn();
    }
    if (path === '/auth/logout') {
      this.endSession();
      return new Response(null, { status: 204 });
    }
    if (path === '/auth/refresh') {
      this.refreshes++;
      const sent = this.refreshCookie; // cookie lúc gửi
      await this.gate;
      if (this.refreshFailure) return this.refreshFailure();
      if (!sent) {
        this.endSession();
        return problem(401, 'SESSION_ENDED');
      }
      if (this.used.has(sent)) return problem(409, 'REFRESH_RACED');
      this.used.add(sent);
      this.refreshCookie = `${sent}'`;
      return this.signedIn();
    }
    if (token !== null && !this.valid.has(token)) return problem(401, 'UNAUTHENTICATED');
    return Response.json({ data: token === null ? 'guest' : token.split(':')[0] });
  };

  private signedIn() {
    const id = this.refreshCookie.split('-')[0];
    const accessToken = `${id}:${crypto.randomUUID()}`;
    this.valid.add(accessToken);
    const account = { id, email: `${id}@example.com`, role: 'CUSTOMER' };
    return Response.json({ data: { accessToken, expiresIn: 900, account } });
  }
}

function problem(status: number, code: string) {
  return Response.json(
    { status, code },
    { status, headers: { 'content-type': 'application/problem+json' } },
  );
}

/** `navigator.locks` tối giản: mỗi lúc một việc, dùng chung cho mọi "tab". */
function fakeLocks() {
  let tail: Promise<unknown> = Promise.resolve();
  return {
    request: (_name: string, work: () => Promise<unknown>) => {
      const result = tail.then(work);
      tail = result.catch(() => {});
      return result;
    },
  };
}

/** Mỗi tab nạp riêng module nên có biến riêng, đúng như hai tab thật. */
async function openTab() {
  vi.resetModules();
  const session = await import('../session');
  const api = await import('../api-client');
  return { ...session, ...api };
}

let server: FakeServer;

beforeEach(() => {
  server = new FakeServer();
  vi.stubGlobal('fetch', server.fetch);
  Object.defineProperty(navigator, 'locks', { value: fakeLocks(), configurable: true });
});

afterEach(() => {
  server.endSession();
  vi.unstubAllGlobals();
});

describe('apiFetch kèm phiên', () => {
  it('khách vãng lai: không hỏi thử phiên, không gửi token', async () => {
    const tab = await openTab();

    await expect(tab.apiData('/cart')).resolves.toBe('guest');
    expect(server.requests).toEqual([{ path: '/cart', token: null }]);
    expect(tab.sessionState().status).toBe('guest');
  });

  it('tải lại trang: xin lại token trước, mọi request đầu tiên đều có token', async () => {
    server.openSession();
    const tab = await openTab();

    const answers = await Promise.all([tab.apiData('/cart'), tab.apiData('/cart/count')]);

    expect(answers).toEqual(['an', 'an']);
    expect(server.refreshes).toBe(1);
    expect(tab.accountId()).toBe('an');
  });

  it('5 request cùng nhận 401: làm mới đúng một lần, cả 5 đều xong', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    server.expireAccessTokens();

    const answers = await Promise.all([1, 2, 3, 4, 5].map((n) => tab.apiData(`/orders/${n}`)));

    expect(answers).toEqual(Array(5).fill('an'));
    expect(server.refreshes).toBe(1);
    expect(server.requests.filter((r) => r.path.startsWith('/orders'))).toHaveLength(10);
  });

  it('401 về muộn, sau khi request khác đã đổi xong: dùng token mới, không đổi lần nữa', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    const old = await tab.currentToken();
    server.expireAccessTokens();
    await tab.renewToken(old);

    await tab.renewToken(old);

    expect(server.refreshes).toBe(1);
  });

  it('token mới vẫn bị 401 thì báo lỗi, không lặp vô hạn', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    server.valid.add = () => server.valid; // server không nhận token nào nữa
    server.expireAccessTokens();

    await expect(tab.apiData('/me')).rejects.toMatchObject({ code: 'UNAUTHENTICATED' });
    expect(server.requests.filter((r) => r.path === '/me')).toHaveLength(2);
  });

  it('phiên đã hết: thành khách, request đang dở báo lỗi chứ không lặng lẽ gửi như khách', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    server.expireAccessTokens();
    server.refreshCookie = '';

    await expect(tab.apiData('/checkout/orders', { method: 'POST' })).rejects.toMatchObject({
      code: 'UNAUTHENTICATED',
    });
    expect(tab.sessionState().status).toBe('guest');
    expect(server.requests.filter((r) => r.path === '/checkout/orders')).toHaveLength(1);
  });

  it('backend lỗi lúc làm mới: báo lỗi nhưng vẫn đang đăng nhập, lần sau thử lại được', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    server.expireAccessTokens();
    server.refreshFailure = () => problem(503, 'SERVICE_UNAVAILABLE');

    await expect(tab.apiData('/me')).rejects.toMatchObject({ status: 503 });
    expect(tab.accountId()).toBe('an');

    server.refreshFailure = null;
    await expect(tab.apiData('/me')).resolves.toBe('an');
  });

  it('sai mật khẩu là 401 của chính API đăng nhập: không đi làm mới token', async () => {
    const tab = await openTab();
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => problem(401, 'INVALID_CREDENTIALS')),
    );

    await expect(tab.signIn({ email: 'an', password: 'x' })).rejects.toMatchObject({
      code: 'INVALID_CREDENTIALS',
    });
    expect(fetch).toHaveBeenCalledTimes(1);
  });
});

describe('việc phải xong trước khi báo đã đăng nhập (gộp giỏ)', () => {
  it('có token để gọi API, mà trang vẫn thấy là khách cho tới khi xong', async () => {
    const tab = await openTab();
    await tab.currentToken();
    const during: string[] = [];

    await tab.signIn({ email: 'an', password: 'x' }, async (token) => {
      expect(server.valid.has(token)).toBe(true);
      during.push(tab.sessionState().status);
    });

    expect(during).toEqual(['guest']);
    expect(tab.accountId()).toBe('an');
  });

  it('request tải giỏ gửi đi giữa lúc đó phải chờ, nên thấy giỏ đã gộp', async () => {
    const tab = await openTab();
    const order: string[] = [];
    let loadingCart!: Promise<unknown>;

    await tab.signIn({ email: 'an', password: 'x' }, async () => {
      loadingCart = tab.apiData('/cart').then(() => order.push('đọc giỏ'));
      await new Promise((resolve) => setTimeout(resolve, 10));
      order.push('gộp xong');
    });
    await loadingCart;

    expect(order).toEqual(['gộp xong', 'đọc giỏ']);
  });

  it('sai mật khẩu thì không chạy', async () => {
    const tab = await openTab();
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => problem(401, 'INVALID_CREDENTIALS')),
    );
    const merge = vi.fn();

    await expect(tab.signIn({ email: 'an', password: 'x' }, merge)).rejects.toThrow();
    expect(merge).not.toHaveBeenCalled();
  });
});

describe('hai tab', () => {
  it('cùng làm mới một lúc: lần lượt từng tab, không ai gặp 409, không ai bị đăng xuất', async () => {
    server.openSession();
    const [a, b] = [await openTab(), await openTab()];

    const answers = await Promise.all([a.apiData('/me'), b.apiData('/me')]);

    expect(answers).toEqual(['an', 'an']);
    expect(server.refreshes).toBe(2); // mỗi tab một lượt; 409 thì đã phải gửi lại lượt thứ ba
  });

  it('trình duyệt không có navigator.locks: tab chậm gặp 409 rồi tự thử lại', async () => {
    Object.defineProperty(navigator, 'locks', { value: undefined, configurable: true });
    server.openSession();
    const [a, b] = [await openTab(), await openTab()];

    const answers = await Promise.all([a.apiData('/me'), b.apiData('/me')]);

    expect(answers).toEqual(['an', 'an']);
    expect(server.refreshes).toBe(3);
  });

  it('đăng nhập trong lúc đang đổi token của phiên cũ: phải chờ, phiên mới không bị ghi đè', async () => {
    server.openSession('an');
    const tab = await openTab();
    let release!: () => void;
    server.gate = new Promise((resolve) => (release = resolve));

    const refreshing = tab.currentToken();
    const signingIn = tab.signIn({ email: 'binh', password: 'x' });
    await new Promise((resolve) => setTimeout(resolve, 10));
    expect(server.requests.map((r) => r.path)).toEqual(['/auth/refresh']);

    release();
    await Promise.all([refreshing, signingIn]);
    expect(server.refreshCookie).toMatch(/^binh/);
    expect(tab.accountId()).toBe('binh');
  });

  it('tab kia đã đổi sang người khác: thao tác của An không chạy dưới tên Bình', async () => {
    const tab = await openTab();
    await tab.signIn({ email: 'an', password: 'x' });
    server.expireAccessTokens();
    server.openSession('binh');

    await expect(tab.apiData('/cart/items', { method: 'POST' })).rejects.toMatchObject({
      code: 'UNAUTHENTICATED',
    });
    expect(tab.accountId()).toBe('binh');
    expect(server.requests.filter((r) => r.path === '/cart/items')).toHaveLength(1);
  });

  it('tab kia đăng xuất: tab này tải lại trang; đăng nhập: tab này vào theo', async () => {
    const [a, b] = [await openTab(), await openTab()];
    const reload = vi.fn();
    const unwatch = b.watchOtherTabs(reload);

    await a.signIn({ email: 'an', password: 'x' });
    await vi.waitFor(() => expect(b.accountId()).toBe('an'));
    expect(reload).not.toHaveBeenCalled();

    await a.signOut();
    await vi.waitFor(() => expect(reload).toHaveBeenCalledTimes(1));
    unwatch();
  });

  it('đăng xuất rồi bấm Back: trang cũ dựng lại từ bộ nhớ thì phải tải lại', async () => {
    const tab = await openTab();
    const reload = vi.fn();
    const unwatch = tab.watchOtherTabs(reload);
    await tab.signIn({ email: 'an', password: 'x' });
    const restored = () =>
      window.dispatchEvent(Object.assign(new Event('pageshow'), { persisted: true }));

    restored();
    expect(reload).not.toHaveBeenCalled(); // vẫn còn phiên

    await tab.signOut();
    restored();
    expect(reload).toHaveBeenCalledTimes(1);
    unwatch();
  });
});

it('token không nằm ở nơi nào JavaScript khác đọc được', async () => {
  const tab = await openTab();
  await tab.signIn({ email: 'an', password: 'x' });
  const token = (await tab.currentToken())!;

  const stored = JSON.stringify([{ ...localStorage }, { ...sessionStorage }, document.cookie]);
  expect(token).toMatch(/^an:/);
  expect(stored).not.toContain(token);
  expect(document.cookie).toBe('signed_in=1');
});
