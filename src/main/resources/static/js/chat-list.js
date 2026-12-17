window.ChatList = (() => {
    const root = document.getElementById('chat-app') || document.getElementById('messenger-app');
    const list = document.getElementById('chat-list');
    const filter = document.getElementById('chat-filter');
    const noResults = document.getElementById('chat-no-results');
    const currentTag = root ? root.dataset.currentTag : null;
    const activeTag = root && root.dataset.chatTag ? root.dataset.chatTag : null;
    const eventHandlers = [];
    const statusHandlers = [];
    let lastStatus = ['connecting', 'подключение…'];

    const esc = value => String(value == null ? '' : value)
        .replaceAll('&', '&amp;')
        .replaceAll('<', '&lt;')
        .replaceAll('>', '&gt;')
        .replaceAll('"', '&quot;');

    function formatTime(iso) {
        const date = new Date(iso);
        const now = new Date();
        const sameDay = date.getFullYear() === now.getFullYear()
            && date.getMonth() === now.getMonth()
            && date.getDate() === now.getDate();
        if (sameDay)
            return date.toLocaleTimeString('ru-RU', { hour: '2-digit', minute: '2-digit' });
        return date.toLocaleDateString('ru-RU', { day: '2-digit', month: '2-digit', year: '2-digit' });
    }

    function previewOf(dto) {
        if (dto.deletedForAll) return 'Удалённое сообщение';
        if (dto.content && dto.content.trim()) {
            const text = dto.content.trim();
            return text.length <= 64 ? text : text.slice(0, 64) + '…';
        }
        const attachments = dto.attachments || [];
        if (attachments.length === 0) return 'Нет сообщений';
        if (attachments.length === 1) {
            const type = attachments[0].type;
            if (type === 'PHOTO') return 'Фотография';
            if (type === 'VIDEO') return 'Видео';
            if (type === 'AUDIO') return 'Аудио';
            return 'Файл';
        }
        return 'Вложения (' + attachments.length + ')';
    }

    function applyFilter() {
        if (!filter || !list) return;
        const raw = filter.value.trim();
        const tagMode = raw.startsWith('@');
        const query = (tagMode ? raw.slice(1) : raw).trim().toLowerCase();
        let visible = 0;
        list.querySelectorAll('.m-chat-row').forEach(row => {
            const haystack = tagMode
                ? (row.dataset.counterpartTag || row.dataset.tag || '').toLowerCase()
                : (row.dataset.title || '').toLowerCase();
            const match = !query || haystack.includes(query);
            row.classList.toggle('is-hidden', !match);
            if (match) visible++;
        });
        if (noResults) noResults.hidden = visible > 0 || list.querySelectorAll('.m-chat-row').length === 0;
    }

    function setUnread(row, count) {
        const badge = row.querySelector('.m-unread');
        if (!badge) return;
        badge.textContent = count > 99 ? '99+' : String(count);
        badge.classList.toggle('is-hidden', count <= 0);
    }

    function setOwnPrefix(row, own) {
        const preview = row.querySelector('.m-chat-preview');
        let prefix = preview.querySelector('.m-chat-prefix');
        if (own && !prefix) {
            prefix = document.createElement('span');
            prefix.className = 'm-chat-prefix';
            prefix.textContent = 'Вы: ';
            preview.prepend(prefix);
        }
        if (!own && prefix) prefix.remove();
    }

    function resort(row) {
        const rows = Array.from(list.querySelectorAll('.m-chat-row'));
        const next = rows.find(r => r !== row && (r.dataset.lastAt || '') < (row.dataset.lastAt || ''));
        if (next) list.insertBefore(row, next); else list.appendChild(row);
    }

    function bumpRow(row, dto) {
        const own = dto.senderTag === currentTag;
        const isActive = row.dataset.tag === activeTag;
        row.dataset.lastAt = dto.sentAtIso;
        row.dataset.lastId = dto.id;
        row.querySelector('.m-chat-time').textContent = formatTime(dto.sentAtIso);
        setOwnPrefix(row, own);
        const text = row.querySelector('.m-chat-preview-text');
        text.textContent = previewOf(dto);
        text.classList.remove('is-muted');
        if (isActive) {
            setUnread(row, 0);
        } else if (!own) {
            const badge = row.querySelector('.m-unread');
            const current = badge && !badge.classList.contains('is-hidden') ? parseInt(badge.textContent, 10) || 0 : 0;
            setUnread(row, current + 1);
        }
        resort(row);
        applyFilter();
    }

    function updateRowFromItem(item) {
        const row = list.querySelector('.m-chat-row[data-tag="' + CSS.escape(item.tag) + '"]');
        if (!row) return;
        row.dataset.title = item.title;
        row.dataset.lastAt = item.lastMessageAtIso;
        row.dataset.lastId = item.lastMessageId || '';
        row.querySelector('.m-chat-name').textContent = item.title;
        row.querySelector('.m-chat-time').textContent = item.lastMessageTime;
        setOwnPrefix(row, item.lastMessageOwn);
        const text = row.querySelector('.m-chat-preview-text');
        text.textContent = item.lastMessagePreview || 'Нет сообщений';
        text.classList.toggle('is-muted', !item.lastMessagePreview);
        setUnread(row, item.tag === activeTag ? 0 : item.unreadCount);
        resort(row);
        applyFilter();
    }

    function createRow(dto) {
        const own = dto.senderTag === currentTag;
        const isActive = dto.chatTag === activeTag;
        const row = document.createElement('a');
        row.className = 'm-chat-row' + (isActive ? ' is-active' : '');
        row.href = '/chats/' + encodeURIComponent(dto.chatTag);
        row.dataset.tag = dto.chatTag;
        row.dataset.title = dto.senderName;
        row.dataset.counterpartTag = dto.senderTag;
        row.dataset.lastAt = dto.sentAtIso;
        row.dataset.lastId = dto.id;
        const avatarInner = dto.senderAvatarUrl
            ? '<img src="' + esc(dto.senderAvatarUrl) + '" alt="">'
            : '<span class="m-avatar-initial">' + esc((dto.senderName || '?').charAt(0).toUpperCase()) + '</span>';
        row.innerHTML =
            '<span class="m-avatar">' + avatarInner + '<span class="m-online"></span></span>' +
            '<span class="m-chat-main"><span class="m-chat-top">' +
            '<span class="m-chat-name">' + esc(dto.senderName) + '</span>' +
            '<span class="m-chat-time">' + esc(formatTime(dto.sentAtIso)) + '</span></span>' +
            '<span class="m-chat-bottom"><span class="m-chat-preview">' +
            (own ? '<span class="m-chat-prefix">Вы: </span>' : '') +
            '<span class="m-chat-preview-text">' + esc(previewOf(dto)) + '</span></span>' +
            '<span class="m-unread' + (own || isActive ? ' is-hidden' : '') + '">1</span></span></span>';
        list.prepend(row);
        applyFilter();
    }

    function handleSidebar(event) {
        if (!list) return;
        const payload = event.payload;
        if (event.type === 'MESSAGE') {
            const row = list.querySelector('.m-chat-row[data-tag="' + CSS.escape(payload.chatTag) + '"]');
            if (row) bumpRow(row, payload); else createRow(payload);
        } else if (event.type === 'MESSAGE_EDITED') {
            const row = list.querySelector('.m-chat-row[data-tag="' + CSS.escape(payload.chatTag) + '"]');
            if (!row || row.dataset.lastId !== payload.id) return;
            row.querySelector('.m-chat-preview-text').textContent = previewOf(payload);
        } else if (event.type === 'CHAT_UPDATED') {
            updateRowFromItem(payload);
        } else if (event.type === 'CHAT_DELETED') {
            const row = list.querySelector('.m-chat-row[data-tag="' + CSS.escape(payload.chatTag) + '"]');
            if (row) row.remove();
            applyFilter();
        } else if (event.type === 'PRESENCE') {
            list.querySelectorAll('.m-chat-row[data-counterpart-tag="' + CSS.escape(payload.userTag) + '"] .m-online')
                .forEach(dot => dot.classList.toggle('is-online', payload.online));
        }
    }

    function setStatus(state, label) {
        lastStatus = [state, label];
        statusHandlers.forEach(handler => handler(state, label));
    }

    function stompFrame(command, headers, body) {
        let frame = command + '\n';
        for (const key of Object.keys(headers)) frame += key + ':' + headers[key] + '\n';
        return frame + '\n' + (body || '') + '\0';
    }

    function parseFrames(raw) {
        return raw.split('\0').map(part => part.replace(/^\n+/, '')).filter(part => part.trim().length > 0).map(part => {
            const separator = part.indexOf('\n\n');
            const head = separator === -1 ? part : part.slice(0, separator);
            const body = separator === -1 ? '' : part.slice(separator + 2);
            return { command: head.split('\n')[0], body };
        });
    }

    function connect() {
        const protocol = location.protocol === 'https:' ? 'wss' : 'ws';
        const socket = new WebSocket(protocol + '://' + location.host + '/ws');
        socket.onopen = () => socket.send(stompFrame('CONNECT', { 'accept-version': '1.2', 'heart-beat': '0,0' }));
        socket.onmessage = event => {
            parseFrames(String(event.data)).forEach(frame => {
                if (frame.command === 'CONNECTED') {
                    setStatus('connected', 'на связи');
                    socket.send(stompFrame('SUBSCRIBE', { id: 'sub-0', destination: '/user/queue/events', ack: 'auto' }));
                    socket.send(stompFrame('SUBSCRIBE', { id: 'sub-1', destination: '/topic/presence', ack: 'auto' }));
                } else if (frame.command === 'MESSAGE') {
                    try {
                        const parsed = JSON.parse(frame.body);
                        handleSidebar(parsed);
                        eventHandlers.forEach(handler => handler(parsed));
                    } catch (err) {
                        console.error(err);
                    }
                } else if (frame.command === 'ERROR') {
                    setStatus('error', 'ошибка');
                }
            });
        };
        socket.onclose = () => {
            setStatus('reconnecting', 'переподключение…');
            setTimeout(connect, 3000);
        };
        socket.onerror = () => socket.close();
    }

    if (filter) filter.addEventListener('input', applyFilter);
    connect();

    return {
        onEvent(handler) {
            eventHandlers.push(handler);
        },
        onStatus(handler) {
            statusHandlers.push(handler);
            handler(lastStatus[0], lastStatus[1]);
        },
        markChatRead(tag) {
            if (!list) return;
            const row = list.querySelector('.m-chat-row[data-tag="' + CSS.escape(tag) + '"]');
            if (row) setUnread(row, 0);
        }
    };
})();