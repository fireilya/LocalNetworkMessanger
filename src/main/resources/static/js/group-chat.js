(() => {
    const app = document.getElementById('chat-app');
    if (!app || app.dataset.isGroup !== 'true') return;

    const chatTag = app.dataset.chatTag;
    const currentTag = app.dataset.currentTag;
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
    const ConfirmDialog = window.ConfirmDialog;
    const RANK = { MEMBER: 0, MODERATOR: 1, ADMIN: 2, CREATOR: 3 };
    const myRank = RANK[app.dataset.myRole] ?? 0;

    const backdrop = document.getElementById('drawer-backdrop');
    const membersDrawer = document.getElementById('members-drawer');
    const settingsDrawer = document.getElementById('settings-drawer');
    const membersList = document.getElementById('members-list');
    const bannedList = document.getElementById('banned-list');
    const bannedSection = document.getElementById('banned-section');
    const membersCount = document.getElementById('members-count');
    const toast = document.getElementById('toast');
    let toastTimer = null;

    const esc = value => String(value == null ? '' : value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');

    function showToast(text, ok) {
        toast.textContent = text;
        toast.style.background = ok ? 'rgba(61,220,132,0.15)' : 'rgba(255,77,94,0.15)';
        toast.style.borderColor = ok ? 'rgba(61,220,132,0.5)' : 'rgba(255,77,94,0.5)';
        toast.style.color = ok ? '#c9f5dd' : '#ffc9cf';
        toast.hidden = false;
        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => { toast.hidden = true; }, 3000);
    }

    function openDrawer(drawer) {
        closeDrawers();
        backdrop.hidden = false;
        drawer.classList.add('open');
        if (drawer === membersDrawer) loadMembers();
    }

    function closeDrawers() {
        backdrop.hidden = true;
        membersDrawer.classList.remove('open');
        settingsDrawer.classList.remove('open');
    }

    document.getElementById('members-btn').addEventListener('click', () => openDrawer(membersDrawer));
    document.getElementById('settings-btn').addEventListener('click', () => openDrawer(settingsDrawer));
    backdrop.addEventListener('click', closeDrawers);
    document.querySelectorAll('[data-close-drawer]').forEach(btn => btn.addEventListener('click', closeDrawers));
    document.addEventListener('keydown', e => {
        if (e.key === 'Escape' && !backdrop.hidden) closeDrawers();
    });

    async function api(path, options) {
        const response = await fetch('/api/groups/' + encodeURIComponent(chatTag) + path, options);
        if (!response.ok) throw new Error(await response.text());
        return response;
    }

    function postForm(path, params) {
        return api(path, {
            method: 'POST',
            headers: {
                [csrfHeader]: csrfToken,
                'Content-Type': 'application/x-www-form-urlencoded'
            },
            body: new URLSearchParams(params).toString()
        });
    }

    function memberRow(member, banned) {
        const rank = RANK[member.role] ?? 0;
        const isMe = member.tag === currentTag;
        const canAct = !banned && !isMe && myRank >= 1 && rank < myRank;
        const canRole = !banned && !isMe && myRank >= 2 && rank < myRank;
        const canUnban = banned && myRank >= 2;

        let actions = '';
        if (!banned && !isMe) {
            actions += '<form class="member-dm-form" method="post" action="/chats/direct">' +
                '<input type="hidden" name="tag" value="' + esc(member.tag) + '">' +
                '<input type="hidden" name="_csrf" value="' + esc(csrfToken) + '">' +
                '<button class="btn-mini" type="submit">Написать</button></form>';
        }
        if (canAct) {
            if (member.muted) {
                actions += '<button class="btn-mini btn-mini-success" data-action="unmute">Снять мут</button>';
            } else {
                actions += '<select class="group-select" data-mute-select>' +
                    '<option value="10">10 минут</option><option value="60">1 час</option>' +
                    '<option value="1440">24 часа</option><option value="permanent">Навсегда</option></select>' +
                    '<button class="btn-mini" data-action="mute">Мут</button>';
            }
            actions += '<button class="btn-mini btn-mini-danger" data-action="kick">Исключить</button>';
        }
        if (canRole) {
            const options = ['MEMBER', 'MODERATOR']
                .concat(myRank === 3 ? ['ADMIN'] : [])
                .map(role => '<option value="' + role + '"' + (role === member.role ? ' selected' : '') + '>' +
                    ({ MEMBER: 'Участник', MODERATOR: 'Модератор', ADMIN: 'Админ' })[role] + '</option>')
                .join('');
            actions += '<select class="group-select" data-role-select>' + options + '</select>' +
                '<button class="btn-mini" data-action="role">Роль</button>';
        }
        if (canUnban)
            actions += '<button class="btn-mini btn-mini-success" data-action="unban">Вернуть</button>';

        const status = member.muted && !banned
            ? '<span class="member-status">' + (member.mutePermanent ? 'Замучен навсегда' : 'Замучен до ' + esc(new Date(member.mutedUntil).toLocaleString('ru-RU'))) + '</span>'
            : '';

        return '<div class="member-row" data-tag="' + esc(member.tag) + '">' +
            '<div class="member-row-head">' +
            '<div class="member-avatar">' + esc((member.name || '?').charAt(0).toUpperCase()) + '</div>' +
            '<div class="member-info"><span class="member-name">' + esc(member.name) + (isMe ? ' (вы)' : '') + '</span>' +
            '<span class="member-tag">@' + esc(member.tag) + '</span></div>' +
            '<span class="member-role member-role-' + esc(member.role) + '">' + esc(member.roleLabel) + '</span></div>' +
            status +
            (actions ? '<div class="member-actions">' + actions + '</div>' : '') +
            '</div>';
    }

    async function loadMembers() {
        membersList.innerHTML = '<p class="drawer-description">Загрузка…</p>';
        try {
            const response = await api('/members', {});
            const data = await response.json();
            membersList.innerHTML = data.active.map(member => memberRow(member, false)).join('') ||
                '<p class="drawer-description">Пока никого</p>';
            bannedList.innerHTML = data.banned.map(member => memberRow(member, true)).join('');
            bannedSection.hidden = data.banned.length === 0 || myRank < 2;
            membersCount.textContent = String(data.active.length);
        } catch (err) {
            membersList.innerHTML = '<p class="drawer-description">Не удалось загрузить: ' + esc(err.message) + '</p>';
        }
    }

    membersDrawer.addEventListener('click', async e => {
        const button = e.target.closest('[data-action]');
        if (!button) return;
        const row = button.closest('.member-row');
        const tag = row.dataset.tag;
        const action = button.dataset.action;
        if (action === 'kick') {
            const ok = await ConfirmDialog.ask({
                title: 'Исключить участника',
                text: '@' + tag + ' будет исключён из чата и не сможет вернуться, пока администратор не вернёт его.',
                confirmLabel: 'Исключить',
                danger: true
            });
            if (!ok) return;
        }
        button.disabled = true;
        try {
            if (action === 'mute') {
                const value = row.querySelector('[data-mute-select]').value;
                await postForm('/members/' + encodeURIComponent(tag) + '/mute',
                    value === 'permanent' ? { permanent: 'true' } : { permanent: 'false', minutes: value });
            } else if (action === 'role') {
                await postForm('/members/' + encodeURIComponent(tag) + '/role',
                    { role: row.querySelector('[data-role-select]').value });
            } else {
                await postForm('/members/' + encodeURIComponent(tag) + '/' + action, {});
            }
            showToast('Готово', true);
            await loadMembers();
        } catch (err) {
            showToast(err.message, false);
        } finally {
            button.disabled = false;
        }
    });

    const welcomeBanner = document.getElementById('welcome-banner');
    if (welcomeBanner) {
        const key = 'lw-welcome-dismissed:' + chatTag;
        if (localStorage.getItem(key)) welcomeBanner.hidden = true;
        document.getElementById('welcome-close').addEventListener('click', () => {
            welcomeBanner.hidden = true;
            localStorage.setItem(key, '1');
        });
    }

    document.getElementById('copy-invite').addEventListener('click', async () => {
        const input = document.getElementById('invite-url');
        try {
            await navigator.clipboard.writeText(input.value);
            showToast('Ссылка скопирована', true);
        } catch (err) {
            input.select();
            document.execCommand('copy');
            showToast('Ссылка скопирована', true);
        }
    });

    const titleForm = document.getElementById('title-form');
    if (titleForm) titleForm.addEventListener('submit', async e => {
        e.preventDefault();
        try {
            await postForm('/settings/title', { title: document.getElementById('title-input').value });
            showToast('Название обновлено', true);
            setTimeout(() => location.reload(), 600);
        } catch (err) {
            showToast(err.message, false);
        }
    });

    const avatarForm = document.getElementById('avatar-form');
    if (avatarForm) avatarForm.addEventListener('submit', async e => {
        e.preventDefault();
        const file = document.getElementById('avatar-input').files[0];
        if (!file) return showToast('Выберите картинку', false);
        if (file.size > 5 * 1024 * 1024) return showToast('Аватарка больше 5 МБ', false);
        const formData = new FormData();
        formData.append('avatar', file);
        try {
            await api('/settings/avatar', { method: 'POST', headers: { [csrfHeader]: csrfToken }, body: formData });
            showToast('Аватарка обновлена', true);
            setTimeout(() => location.reload(), 600);
        } catch (err) {
            showToast(err.message, false);
        }
    });

    const welcomeForm = document.getElementById('welcome-form');
    if (welcomeForm) welcomeForm.addEventListener('submit', async e => {
        e.preventDefault();
        try {
            await postForm('/settings/welcome', { welcomeMessage: document.getElementById('welcome-input').value });
            showToast('Приветствие обновлено', true);
            setTimeout(() => location.reload(), 600);
        } catch (err) {
            showToast(err.message, false);
        }
    });

    const visibilityForm = document.getElementById('visibility-form');
    if (visibilityForm) visibilityForm.addEventListener('submit', async e => {
        e.preventDefault();
        try {
            await postForm('/settings/visibility', { visibility: document.getElementById('visibility-select').value });
            showToast('Тип чата обновлён', true);
        } catch (err) {
            showToast(err.message, false);
        }
    });

    const deleteBtn = document.getElementById('delete-group');
    if (deleteBtn) deleteBtn.addEventListener('click', async () => {
        const ok = await ConfirmDialog.ask({
            title: 'Удалить группу',
            text: 'Чат, все сообщения и файлы будут удалены у всех участников. Это необратимо.',
            confirmLabel: 'Удалить чат',
            danger: true
        });
        if (!ok) return;
        try {
            await api('', { method: 'DELETE', headers: { [csrfHeader]: csrfToken } });
            location.href = '/groups';
        } catch (err) {
            showToast(err.message, false);
        }
    });

    const leaveBtn = document.getElementById('leave-group');
    if (leaveBtn) leaveBtn.addEventListener('click', async () => {
        const ok = await ConfirmDialog.ask({
            title: 'Покинуть группу',
            text: 'Вы выйдете из чата. Вернуться можно будет по пригласительной ссылке или если группа открытая.',
            confirmLabel: 'Покинуть',
            danger: true
        });
        if (!ok) return;
        try {
            await api('/leave', { method: 'POST', headers: { [csrfHeader]: csrfToken } });
            location.href = '/groups';
        } catch (err) {
            showToast(err.message, false);
        }
    });
})();