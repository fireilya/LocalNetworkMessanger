(() => {
    const esc = value => String(value == null ? '' : value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');

    const form = document.getElementById('groups-search-form');
    const input = document.getElementById('groups-search-input');
    const results = document.getElementById('groups-results');
    const empty = document.getElementById('groups-search-empty');
    const count = document.getElementById('groups-results-count');

    if (form && input && results) {
        const csrfToken = document.querySelector('meta[name="_csrf"]').content;
        let timer = null;
        let controller = null;

        function cardHtml(group) {
            const initial = esc((group.title || '?').charAt(0).toUpperCase());
            const description = group.description
                ? '<p class="group-card-description">' + esc(group.description) + '</p>' : '';
            const roleBadge = group.member
                ? '<span class="role-badge role-user">Вы: ' + esc(group.myRole) + '</span>' : '';
            const action = group.member
                ? '<a class="btn-write" href="/chats/' + encodeURIComponent(group.tag) + '">Открыть</a>'
                : '<form method="post" action="/groups/' + encodeURIComponent(group.tag) + '/join">' +
                '<input type="hidden" name="_csrf" value="' + esc(csrfToken) + '">' +
                '<button class="btn-write" type="submit">Вступить</button></form>';
            return '<article class="user-card group-card">' +
                '<div class="avatar avatar-lg avatar-group">' + initial + '</div>' +
                '<h3 class="user-card-name">' + esc(group.title) + '</h3>' +
                '<span class="tag-chip">@' + esc(group.tag) + '</span>' +
                description +
                '<div class="group-card-meta"><span class="type-badge">' + esc(group.visibilityLabel) + '</span>' +
                '<span class="group-card-count">' + esc(group.membersCount) + '</span></div>' +
                roleBadge + action + '</article>';
        }

        function render(groups, query) {
            results.innerHTML = groups.map(cardHtml).join('');
            count.textContent = String(groups.length);
            if (empty) {
                empty.hidden = groups.length > 0;
                const title = empty.querySelector('.empty-title');
                const sub = empty.querySelector('.empty-sub');
                if (title && sub) {
                    title.textContent = query ? 'Групп не нашли' : 'Найдите группу';
                    sub.textContent = query
                        ? 'Попробуйте сократить запрос. Обычный текст ищет по названию, «@» — по тегу.'
                        : 'Введите название для поиска по названию или @тег для поиска по тегу. В выдаче — открытые группы и те, где вы уже состоите.';
                }
            }
        }

        async function run() {
            const query = input.value.trim();
            history.replaceState(null, '', query ? '/groups?q=' + encodeURIComponent(query) : '/groups');
            if (!query) {
                render([], '');
                return;
            }
            if (controller) controller.abort();
            controller = new AbortController();
            try {
                const response = await fetch('/api/groups/search?q=' + encodeURIComponent(query), { signal: controller.signal });
                if (response.ok) render(await response.json(), query);
            } catch (err) {
                if (err.name !== 'AbortError') console.error(err);
            }
        }

        input.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(run, 350);
        });
        form.addEventListener('submit', e => {
            e.preventDefault();
            clearTimeout(timer);
            run();
        });
    }

    const newForm = document.getElementById('group-new-form');
    if (newForm) {
        const avatar = document.getElementById('avatar');
        const avatarError = document.getElementById('group-avatar-error');
        newForm.addEventListener('submit', e => {
            const file = avatar.files[0];
            let message = null;
            if (file && file.size > 5 * 1024 * 1024) message = 'Аватарка должна быть не больше 5 МБ';
            else if (file && !file.type.startsWith('image/')) message = 'Аватарка должна быть картинкой';
            if (message) {
                e.preventDefault();
                if (avatarError) {
                    avatarError.textContent = message;
                    avatarError.hidden = false;
                }
            } else if (avatarError) {
                avatarError.hidden = true;
            }
        });
        avatar.addEventListener('change', () => {
            if (avatarError) avatarError.hidden = true;
        });
    }
})();