"use strict";

let currentUser = null,
    catalog = null,
    csrf = null,
    selectedManagerOrderId = null,
    masters = [],
    pendingOrder = false,
    quoteSequence = 0;

const selection = {
    patternId: null,
    fabricId: null,
    color: '',
    print: '',
    size: ''
};

const $ = id => document.getElementById(id);

const statusNames = {
    FORMED: 'Оформлен',
    IN_WORK: 'В работе',
    COMPLETED: 'Завершён'
};

const roleNames = {
    CLIENT: 'Клиент',
    MANAGER: 'Менеджер',
    MASTER: 'Мастер',
    ADMIN: 'Администратор'
};

function node(tag, text, cls) {
    const e = document.createElement(tag);
    if (text !== undefined) e.textContent = text;
    if (cls) e.className = cls;
    return e;
}

function notice(text) {
    $('notice').textContent = text;
    $('notice').hidden = false;
}

async function token() {
    const r = await fetch('/api/auth/csrf');
    if (!r.ok) throw Error('Не удалось получить защитный токен');
    csrf = await r.json();
}

async function api(url, method = 'GET', body) {
    if (method !== 'GET' && !csrf) await token();
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (method !== 'GET') headers[csrf.header] = csrf.token;
    const r = await fetch(url, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body)
    });
    const text = await r.text();
    let data;
    try {
        data = text ? JSON.parse(text) : null;
    } catch {
        throw Error('Сервер вернул неожиданный ответ');
    }
    if (!r.ok) {
        throw Error(data?.error || (
            r.status === 401 ? 'Войдите в аккаунт' :
            r.status === 403 ? 'Недостаточно прав или сессия истекла. Обновите страницу.' :
            'Ошибка запроса'
        ));
    }
    return data;
}

function run(fn) {
    return async e => {
        try {
            await fn(e);
        } catch (err) {
            notice(err.message);
        }
    };
}

function button(text, action, cls) {
    const b = node('button', text, cls);
    b.type = 'button';
    b.addEventListener('click', run(action));
    return b;
}

function image(url, alt) {
    const im = node('img');
    im.src = url;
    im.alt = alt;
    im.loading = 'lazy';
    im.decoding = 'async';
    im.width = 160;
    im.height = 130;
    return im;
}

function money(value) {
    return new Intl.NumberFormat('ru-RU', {
        style: 'currency',
        currency: 'RUB'
    }).format(value);
}

function date(value) {
    return value ? new Date(value + 'T12:00:00').toLocaleDateString('ru-RU') : 'Срок требует уточнения';
}

function renderChoices(id, items, key) {
    const list = $(id);
    list.replaceChildren();
    for (const item of items) {
        const b = button('', async () => {
            selection[key] = item.value;
            renderCatalog();
            await quote();
        }, 'item' + (selection[key] === item.value ? ' selected' : ''));

        b.setAttribute('aria-pressed', String(selection[key] === item.value));
        if (item.image) b.append(image(item.image, item.label));
        if (item.hex) {
            const sw = node('span', undefined, 'swatch');
            sw.style.backgroundColor = item.hex;
            b.append(sw);
        }
        b.append(node('span', item.label));
        if (item.detail) b.append(node('small', item.detail));
        list.append(b);
    }
}

function renderCatalog() {
    const scroll = {};
    for (const id of ['patternsList', 'fabricsList', 'colorsList', 'printsList']) {
        scroll[id] = $(id).scrollTop;
    }

    renderChoices('patternsList', catalog.patterns.map(p => ({
        value: p.id,
        label: p.name,
        image: p.imageUrl,
        detail: '×' + p.consumption + ' · ' + (p.dueDays ? p.dueDays + ' дн.' : 'срок уточняется')
    })), 'patternId');

    renderChoices('fabricsList', catalog.fabrics.map(f => ({
        value: f.id,
        label: f.name,
        image: f.imageUrl,
        detail: f.pricePerMeter + ' ₽/м'
    })), 'fabricId');

    renderChoices('colorsList', Object.entries(catalog.colors).map(([name, hex]) => ({
        value: name,
        label: name,
        hex
    })), 'color');

    const paths = {
        zebra: 'zebra',
        leopard: 'leopard',
        checked: 'check',
        'polka dot': 'polka_dot'
    };

    renderChoices('printsList', [
        { value: '', label: 'Без принта', detail: 'Без доплаты' },
        ...catalog.prints.map(p => ({
            value: p,
            label: p,
            image: '/img/prints/' + paths[p] + '.jpg'
        }))
    ], 'print');

    $('sizesList').replaceChildren(...catalog.sizes.map(s => {
        const b = button(s, async () => {
            selection.size = s;
            renderCatalog();
            await quote();
        }, 'size' + (selection.size === s ? ' selected' : ''));
        b.setAttribute('aria-pressed', String(selection.size === s));
        return b;
    }));

    for (const [id, pos] of Object.entries(scroll)) {
        $(id).scrollTop = pos;
    }

    const p = catalog.patterns.find(p => p.id === selection.patternId);
    $('dueHint').textContent = p ? (
        p.dueDays ? 'Срок: ' + p.dueDays + ' дн. с даты оформления' : 'Срок изготовления уточняется в ателье.'
    ) : '';
}

async function quote() {
    const seq = ++quoteSequence;
    if (!selection.patternId || !selection.fabricId || !selection.color || !selection.size) {
        $('costValue').textContent = 'Выберите параметры';
        return;
    }
    const q = await api('/api/client/quote', 'POST', selection);
    if (seq === quoteSequence) $('costValue').textContent = money(q.cost);
}

function orderCard(o) {
    const card = node('article', undefined, 'card');
    const im = image(o.pattern.imageUrl, o.pattern.name);
    im.className = 'preview';
    card.append(
        im,
        node('h3', 'Заказ №' + o.id),
        node('span', statusNames[o.status], 'status ' + o.status),
        node('p', o.pattern.name + ' · ' + o.fabric.name),
        node('p', 'Цвет: ' + o.color + ' · Принт: ' + (o.print || 'нет') + ' · Размер: ' + o.size.toUpperCase()),
        node('p', 'Стоимость: ' + money(o.cost)),
        node('p', 'Оформлен: ' + date(o.createdDate) + ' · Срок: ' + date(o.dueDate))
    );
    if (o.status === 'COMPLETED') {
        card.append(node('p', 'Ваш заказ готов, заберите его в нашем магазине, оплата на месте.', 'ready'));
    }
    return card;
}

async function clientOrders() {
    const orders = await api('/api/client/orders');
    $('clientOrdersList').replaceChildren(...orders.map(orderCard));
    if (!orders.length) {
        $('clientOrdersList').append(node('p', 'У вас пока нет заказов.', 'empty'));
    }
}

function openLogin() {
    $('loginError').textContent = '';
    $('loginModal').showModal();
    $('loginEmail').focus();
}

async function placeOrder() {
    if (!selection.patternId || !selection.fabricId || !selection.color || !selection.size) {
        throw Error('Выберите выкройку, ткань, цвет и размер');
    }
    if (!currentUser) {
        pendingOrder = true;
        openLogin();
        return;
    }
    $('orderBtn').disabled = true;
    try {
        const o = await api('/api/client/order', 'POST', selection);
        pendingOrder = false;
        notice('Заказ №' + o.id + ' оформлен. Стоимость: ' + money(o.cost));
        await clientOrders();
    } finally {
        $('orderBtn').disabled = false;
    }
}

async function route() {
    for (const role of ['client', 'manager', 'master', 'admin']) {
        $(role + 'Screen').hidden = true;
    }
    const role = currentUser?.role || 'CLIENT';
    $(role.toLowerCase() + 'Screen').hidden = false;
    $('userInfo').textContent = currentUser ? currentUser.email + ' · ' + roleNames[role] : '';
    $('loginBtn').hidden = !!currentUser;
    $('logoutBtn').hidden = !currentUser;
    $('passwordBtn').hidden = !currentUser;
    $('clientOrdersBlock').hidden = !currentUser || role !== 'CLIENT';

    if (role === 'CLIENT' && currentUser) await clientOrders();
    if (role === 'MANAGER') await manager();
    if (role === 'MASTER') await master();
    if (role === 'ADMIN') await admin();
}

async function manager() {
    const params = new URLSearchParams({ search: $('orderSearch').value });
    if ($('statusFilter').value) params.set('status', $('statusFilter').value);
    const orders = await api('/api/manager/orders?' + params);
    masters = await api('/api/manager/masters');
    if (!orders.some(o => o.id === selectedManagerOrderId && o.status === 'FORMED')) {
        selectedManagerOrderId = null;
    }
    $('managerOrdersList').replaceChildren(...orders.map(o => {
        const c = orderCard(o);
        c.prepend(node('p', o.client.email));
        if (o.id === selectedManagerOrderId) c.classList.add('selected');
        if (o.status === 'FORMED') {
            c.append(button(o.id === selectedManagerOrderId ? 'Выбран' : 'Выбрать заказ', async () => {
                selectedManagerOrderId = o.id;
                await manager();
            }));
        }
        return c;
    }));
    if (!orders.length) {
        $('managerOrdersList').append(node('p', 'Заказы не найдены.', 'empty'));
    }
    renderMasters();
}

function renderMasters() {
    $('mastersList').replaceChildren(...masters
        .filter(m => m.busy ? $('busyFilter').checked : $('freeFilter').checked)
        .map(m => {
            const c = node('article', undefined, 'card');
            c.append(
                node('p', m.email),
                node('span', m.busy ? 'Занят' : 'Свободен', 'status')
            );
            if (!m.busy) {
                const b = button('Назначить выбранный заказ', async () => {
                    await api('/api/manager/assign', 'POST', {
                        orderId: selectedManagerOrderId,
                        masterId: m.id
                    });
                    selectedManagerOrderId = null;
                    notice('Заказ назначен мастеру');
                    await manager();
                });
                b.disabled = !selectedManagerOrderId;
                c.append(b);
            }
            return c;
        })
    );
}

async function master() {
    const o = await api('/api/master/order');
    $('masterOrderInfo').replaceChildren();
    if (!o) {
        $('masterOrderInfo').append(node('p', 'Сейчас у вас нет активного заказа.', 'empty'));
        return;
    }
    const c = orderCard(o);
    c.append(button('Завершить заказ', async () => {
        await api('/api/master/complete?orderId=' + o.id, 'POST');
        notice('Заказ завершён. Клиент увидит сообщение в личном кабинете.');
        await master();
    }));
    $('masterOrderInfo').append(c);
}

function resetStaff() {
    $('staffForm').reset();
    $('staffId').value = '';
    $('saveStaff').textContent = 'Добавить';
}

async function admin() {
    const [stats, users] = await Promise.all([
        api('/api/admin/statistics'),
        api('/api/admin/users?search=' + encodeURIComponent($('userSearch').value))
    ]);

    $('statistics').replaceChildren(...Object.entries({
        users: 'Пользователи',
        managers: 'Менеджеры',
        masters: 'Мастера',
        orders: 'Заказы'
    }).map(([key, title]) => {
        const d = node('div', title, 'stat');
        d.append(node('strong', stats[key]));
        return d;
    }));

    const wrap = node('div', undefined, 'table-wrap'),
          table = node('table'),
          head = node('thead'),
          hr = node('tr'),
          body = node('tbody');

    ['Почта', 'Роль', 'Действия'].forEach(t => hr.append(node('th', t)));
    head.append(hr);
    table.append(head, body);

    for (const u of users) {
        const row = node('tr'),
              actions = node('td');
        row.append(
            node('td', u.email),
            node('td', roleNames[u.role]),
            actions
        );
        if (['MANAGER', 'MASTER'].includes(u.role)) {
            actions.append(
                button('Изменить', () => {
                    $('staffId').value = u.id;
                    $('staffEmail').value = u.email;
                    $('staffRole').value = u.role;
                    $('staffPassword').value = '';
                    $('saveStaff').textContent = 'Сохранить';
                    $('staffEmail').focus();
                }, 'secondary'),
                button('Удалить', async () => {
                    if (!confirm('Удалить сотрудника ' + u.email + '? История заказов сохранится.')) return;
                    await api('/api/admin/users/' + u.id, 'DELETE');
                    notice('Сотрудник удалён');
                    await admin();
                }, 'secondary')
            );
        }
        body.append(row);
    }
    wrap.append(table);
    $('adminUsersList').replaceChildren(wrap);
    if (!users.length) {
        $('adminUsersList').append(node('p', 'Пользователи не найдены.', 'empty'));
    }
}

$('loginBtn').addEventListener('click', openLogin);
$('closeLogin').addEventListener('click', () => {
    $('loginModal').close();
    pendingOrder = false;
});
$('logoutBtn').addEventListener('click', run(async () => {
    await api('/api/auth/logout', 'POST');
    currentUser = null;
    csrf = null;
    pendingOrder = false;
    $('notice').hidden = true;
    await route();
}));

$('loginForm').addEventListener('submit', async e => {
    e.preventDefault();
    const b = e.submitter;
    b.disabled = true;
    try {
        currentUser = await api('/api/auth/' + ($('registerMode').checked ? 'register' : 'login'), 'POST', {
            email: $('loginEmail').value.trim(),
            password: $('loginPassword').value
        });
        $('loginPassword').value = '';
        $('loginModal').close();
        await token();
        await route();
        if (pendingOrder && currentUser.role === 'CLIENT') await placeOrder();
        else pendingOrder = false;
    } catch (err) {
        $('loginError').textContent = err.message;
    } finally {
        b.disabled = false;
    }
});

$('orderBtn').addEventListener('click', run(placeOrder));
$('refreshClient').addEventListener('click', run(clientOrders));
$('refreshManager').addEventListener('click', run(manager));
$('refreshMaster').addEventListener('click', run(master));
$('statusFilter').addEventListener('change', run(manager));

let searchTimer;
for (const [id, fn] of [['orderSearch', manager], ['userSearch', admin]]) {
    $(id).addEventListener('input', () => {
        clearTimeout(searchTimer);
        searchTimer = setTimeout(run(fn), 250);
    });
}
for (const id of ['freeFilter', 'busyFilter']) {
    $(id).addEventListener('change', renderMasters);
}

$('cancelEdit').addEventListener('click', resetStaff);
$('staffForm').addEventListener('submit', run(async e => {
    e.preventDefault();
    const id = $('staffId').value,
          password = $('staffPassword').value;
    await api('/api/admin/users' + (id ? '/' + id : ''), id ? 'PUT' : 'POST', {
        email: $('staffEmail').value.trim(),
        role: $('staffRole').value,
        password: password || null
    });
    resetStaff();
    notice('Данные сотрудника сохранены');
    await admin();
}));

async function init() {
    await token();
    catalog = await api('/api/client/catalog');
    renderCatalog();
    const me = await api('/api/auth/me');
    currentUser = me?.id ? me : null;
    await route();
}

init().catch(e => notice(e.message));

setInterval(() => {
    if (currentUser?.role === 'CLIENT' && !document.hidden) {
        clientOrders().catch(() => {});
    }
}, 30000);

$('passwordBtn').addEventListener('click', () => {
    $('passwordForm').reset();
    $('passwordError').textContent = '';
    $('passwordModal').showModal();
});
$('closePassword').addEventListener('click', () => {
    $('passwordModal').close();
    $('passwordForm').reset();
});
$('passwordForm').addEventListener('submit', async e => {
    e.preventDefault();
    e.submitter.disabled = true;
    try {
        await api('/api/auth/password', 'POST', {
            currentPassword: $('currentPassword').value,
            newPassword: $('newPassword').value
        });
        $('passwordModal').close();
        $('passwordForm').reset();
        currentUser = null;
        csrf = null;
        await route();
        notice('Пароль изменён. Войдите заново.');
    } catch (err) {
        $('passwordError').textContent = err.message;
    } finally {
        e.submitter.disabled = false;
    }
});