(() => {
    const form = document.getElementById('search-form');
    const input = document.getElementById('search-input');
    const results = document.getElementById('results');
    const empty = document.getElementById('search-empty');
    const count = document.getElementById('results-count');
    if (!form || !input || !results) return;

    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    let timer = null;
    let controller = null;

    const esc = value => String(value == null ? '' : value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');

    function cardHtml(user) {
        const initial = esc((user.name || '?').charAt(0).toUpperCase());
        return '<article class="user-card">' +
            '<div class="avatar avatar-lg">' + initial + '</div>' +
            '<h3 class="user-card-name">' + esc(user.name) + '</h3>' +
            '<span class="tag-chip">@' + esc(user.tag) + '</span>' +
            '<form method="post" action="/chats/direct">' +
            '<input type="hidden" name="_csrf" value="' + esc(csrfToken) + '">' +
            '<input type="hidden" name="tag" value="' + esc(user.tag) + '">' +
            '<button class="btn-write" type="submit">' +
            '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M21 11.5a8.38 8.38 0 0 1-8.5 8.5 8.5 8.5 0 0 1-3.8-.9L3 21l1.9-5.7a8.5 8.5 0 1 1 16.1-3.8z"/></svg>' +
            'Написать</button></form></article>';
    }

    function render(users, query) {
        results.innerHTML = users.map(cardHtml).join('');
        count.textContent = String(users.length);
        if (empty) {
            empty.hidden = users.length > 0;
            const title = empty.querySelector('.empty-title');
            const sub = empty.querySelector('.empty-sub');
            if (title && sub) {
                title.textContent = query ? 'Никого не нашли' : 'Найдите человека';
                sub.textContent = query
                    ? 'Обычный текст ищет по имени, «@» — по тегу. Попробуйте сократить запрос.'
                    : 'Введите имя для поиска по имени или @тег для поиска по тегу.';
            }
        }
    }

    async function run() {
        const query = input.value.trim();
        history.replaceState(null, '', query ? '/search?q=' + encodeURIComponent(query) : '/search');
        if (!query) {
            render([], '');
            return;
        }
        if (controller) controller.abort();
        controller = new AbortController();
        try {
            const response = await fetch('/api/users/search?q=' + encodeURIComponent(query), { signal: controller.signal });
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
})();