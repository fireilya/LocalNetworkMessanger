(() => {
    const app = document.getElementById('chat-app');
    if (!app) return;

    const chatTag = app.dataset.chatTag;
    const currentTag = app.dataset.currentTag;
    const isGroup = app.dataset.isGroup === 'true';
    const counterpartTag = app.dataset.counterpartTag || null;
    const canDeleteAny = app.dataset.canDeleteAny === 'true';
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;
    const ConfirmDialog = window.ConfirmDialog;

    const panel = document.getElementById('chat-panel');
    const viewport = document.getElementById('messages-viewport');
    const list = document.getElementById('messages-list');
    const loadMoreBtn = document.getElementById('load-more');
    const messageInput = document.getElementById('message-input');
    const sendBtn = document.getElementById('send-btn');
    const attachBtn = document.getElementById('attach-btn');
    const fileInput = document.getElementById('file-input');
    const fileChips = document.getElementById('file-chips');
    const dropOverlay = document.getElementById('drop-overlay');
    const wsStatus = document.getElementById('ws-status');
    const lightbox = document.getElementById('lightbox');
    const lightboxImg = document.getElementById('lightbox-img');
    const lightboxClose = document.getElementById('lightbox-close');
    const toast = document.getElementById('toast');
    const composer = document.getElementById('composer');
    const composerState = document.getElementById('composer-state');
    const composerStateLabel = document.getElementById('composer-state-label');
    const composerStatePreview = document.getElementById('composer-state-preview');
    const composerStateCancel = document.getElementById('composer-state-cancel');
    const typingIndicator = document.getElementById('typing-indicator');
    const typingText = document.getElementById('typing-text');
    const presence = document.getElementById('presence');
    const blockBtn = document.getElementById('block-btn');
    const blockLabel = document.getElementById('block-label');
    const deleteChatBtn = document.getElementById('delete-chat');
    const composerBlocked = document.getElementById('composer-blocked');
    const composerBlockedText = document.getElementById('composer-blocked-text');
    const unblockBtn = document.getElementById('unblock-btn');
    const composerMuted = document.getElementById('composer-muted');
    const composerMutedText = document.getElementById('composer-muted-text');

    const MAX_FILES = 10;
    const MAX_FILE_BYTES = 10 * 1024 * 1024;
    const renderedIds = new Set(Array.from(list.querySelectorAll('.msg')).map(el => el.dataset.id));
    let selectedFiles = [];
    let sending = false;
    let loadingHistory = false;
    let hasMore = list.querySelectorAll('.msg').length >= 50;
    let toastTimer = null;
    let dragDepth = 0;
    let replyState = null;
    let editState = null;
    let counterpartLastRead = app.dataset.counterpartLastRead || null;
    let blockedByMe = app.dataset.blockedByMe === 'true';
    let blockedMe = app.dataset.blockedMe === 'true';
    let muted = app.dataset.muted === 'true';
    let mutePermanent = app.dataset.mutePermanent === 'true';
    let mutedUntilLabel = app.dataset.mutedUntilLabel || null;
    let typingHideTimer = null;
    let lastTypingSent = 0;
    let lastReadSent = 0;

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
        toastTimer = setTimeout(() => { toast.hidden = true; }, 3200);
    }

    function composerLocked() {
        return blockedByMe || blockedMe || muted;
    }

    function nearBottom() {
        return viewport.scrollHeight - viewport.scrollTop - viewport.clientHeight < 120;
    }

    function scrollToBottom() {
        viewport.scrollTop = viewport.scrollHeight;
    }

    function oldestCursor() {
        const first = list.querySelector('.msg');
        return first ? first.dataset.sentAt : null;
    }

    function findMessage(id) {
        return list.querySelector('.msg[data-id="' + id + '"]');
    }

    function previewOf(dto) {
        if (dto.deletedForAll) return 'Удалённое сообщение';
        if (dto.content && dto.content.trim()) {
            const text = dto.content.trim();
            return text.length <= 100 ? text : text.slice(0, 100) + '…';
        }
        const count = dto.attachments ? dto.attachments.length : 0;
        return count > 0 ? 'Вложение (' + count + ')' : '';
    }

    function avatarHtml(dto) {
        if (dto.senderAvatarUrl)
            return '<div class="msg-avatar"><img src="' + esc(dto.senderAvatarUrl) + '" alt=""></div>';
        return '<div class="msg-avatar">' + esc((dto.senderName || '?').charAt(0).toUpperCase()) + '</div>';
    }

    function attachmentHtml(att) {
        if (att.type === 'PHOTO') {
            const src = att.thumbnailUrl || att.url;
            return '<a class="att-photo" href="' + esc(att.url) + '" target="_blank" rel="noopener">' +
                '<img src="' + esc(src) + '" alt="' + esc(att.name) + '" loading="lazy"></a>';
        }
        if (att.type === 'VIDEO')
            return '<video class="att-video" controls preload="metadata" src="' + esc(att.url) + '"></video>';
        if (att.type === 'AUDIO')
            return '<audio class="att-audio" controls preload="metadata" src="' + esc(att.url) + '"></audio>';
        return '<a class="att-file" href="' + esc(att.url) + '">' +
            '<span class="att-file-icon"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/><path d="M12 18v-6"/><path d="m9 15 3 3 3-3"/></svg></span>' +
            '<span class="att-file-meta"><span class="att-file-name">' + esc(att.name) + '</span>' +
            '<span class="att-file-size">' + esc(att.sizeLabel) + '</span></span></a>';
    }

    function quoteHtml(reply) {
        return '<button class="msg-reply-quote' + (reply.deleted ? ' is-deleted' : '') + '" type="button" data-reply-id="' + esc(reply.id) + '">' +
            '<span class="msg-reply-author">' + esc(reply.senderName) + '</span>' +
            '<span class="msg-reply-preview">' + esc(reply.preview) + '</span></button>';
    }

    function checkHtml() {
        return '<span class="msg-check">' +
            '<svg class="check-one" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12 5 5L20 7"/></svg>' +
            '<svg class="check-two" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="m2 12 5 5L17 7"/><path d="m12 14 2 3L24 7"/></svg></span>';
    }

    function toolbarHtml(dto, own) {
        let html = '<div class="msg-toolbar">' +
            '<button class="msg-action" data-action="reply" type="button" title="Ответить"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M9 17 4 12l5-5"/><path d="M20 18v-2a4 4 0 0 0-4-4H4"/></svg></button>';
        if (own)
            html += '<button class="msg-action" data-action="edit" type="button" title="Изменить"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 20h9"/><path d="M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4z"/></svg></button>';
        html += '<button class="msg-action" data-action="delete-me" type="button" title="Удалить у меня"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6"/><path d="M10 11v6m4-6v6"/></svg></button>';
        if (own || canDeleteAny)
            html += '<button class="msg-action msg-action-danger" data-action="delete-all" type="button" title="Удалить у всех"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18"/><path d="M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6"/><path d="m10 11 4 6m0-6-4 6"/></svg></button>';
        return html + '</div>';
    }

    function buildMessage(dto) {
        const own = dto.senderTag === currentTag;
        const el = document.createElement('div');
        el.dataset.id = dto.id;
        el.dataset.sentAt = dto.sentAtIso;
        el.dataset.senderTag = dto.senderTag;

        if (dto.system) {
            el.className = 'msg msg-system';
            el.innerHTML = '<span class="msg-system-pill">' + esc(dto.content) + '</span>';
            return el;
        }

        el.className = 'msg' + (own ? ' msg-own' : '');
        let bubble = dto.replyTo ? quoteHtml(dto.replyTo) : '';
        if (dto.content) bubble += '<p class="msg-text">' + esc(dto.content) + '</p>';
        if (dto.attachments && dto.attachments.length)
            bubble += '<div class="msg-attachments">' + dto.attachments.map(attachmentHtml).join('') + '</div>';

        el.innerHTML =
            avatarHtml(dto) +
            '<div class="msg-body"><div class="msg-meta">' +
            '<span class="msg-author">' + esc(dto.senderName) + '</span>' +
            '<span class="msg-time">' + esc(dto.sentAt) + '</span>' +
            (dto.editedAt ? '<span class="msg-edited">изменено</span>' : '') +
            (own && !isGroup ? checkHtml() : '') +
            '</div>' + toolbarHtml(dto, own) +
            '<div class="msg-bubble">' + bubble + '</div></div>';
        return el;
    }

    function markReadChecks() {
        if (isGroup) return;
        list.querySelectorAll('.msg-own').forEach(el => {
            const check = el.querySelector('.msg-check');
            if (!check) return;
            const read = counterpartLastRead && el.dataset.sentAt <= counterpartLastRead;
            check.classList.toggle('read', !!read);
            check.title = read ? 'Прочитано' : 'Отправлено';
        });
    }

    function markQuotesDeleted(id) {
        list.querySelectorAll('.msg-reply-quote[data-reply-id="' + id + '"]').forEach(quote => {
            quote.classList.add('is-deleted');
            quote.querySelector('.msg-reply-preview').textContent = 'Удалённое сообщение';
        });
    }

    function appendMessage(dto, forceScroll) {
        if (renderedIds.has(dto.id)) return;
        renderedIds.add(dto.id);
        const shouldScroll = forceScroll || nearBottom();
        list.appendChild(buildMessage(dto));
        markReadChecks();
        if (shouldScroll) scrollToBottom();
    }

    function applyEdit(dto) {
        const el = findMessage(dto.id);
        if (el) {
            el.replaceWith(buildMessage(dto));
            markReadChecks();
        }
        list.querySelectorAll('.msg-reply-quote[data-reply-id="' + dto.id + '"] .msg-reply-preview')
            .forEach(el2 => { el2.textContent = previewOf(dto); });
    }

    function applyDeleted(id) {
        const el = findMessage(id);
        if (el) {
            el.remove();
            renderedIds.delete(id);
        }
        markQuotesDeleted(id);
    }

    function updateLoadMore() {
        if (loadMoreBtn) loadMoreBtn.hidden = !hasMore;
    }

    async function loadHistory() {
        if (loadingHistory || !hasMore) return;
        const cursor = oldestCursor();
        if (!cursor) return;
        loadingHistory = true;
        if (loadMoreBtn) loadMoreBtn.disabled = true;
        const previousHeight = viewport.scrollHeight;
        try {
            const response = await fetch('/api/chats/' + encodeURIComponent(chatTag) + '/messages?before=' + encodeURIComponent(cursor));
            if (!response.ok) throw new Error(await response.text());
            const messages = await response.json();
            const fragment = document.createDocumentFragment();
            messages.forEach(dto => {
                if (renderedIds.has(dto.id)) return;
                renderedIds.add(dto.id);
                fragment.appendChild(buildMessage(dto));
            });
            list.prepend(fragment);
            viewport.scrollTop = viewport.scrollHeight - previousHeight;
            hasMore = messages.length >= 50;
            updateLoadMore();
            markReadChecks();
        } catch (err) {
            showToast('Не удалось загрузить историю: ' + err.message, false);
        } finally {
            loadingHistory = false;
            if (loadMoreBtn) loadMoreBtn.disabled = false;
        }
    }

    async function jumpToMessage(id) {
        let el = findMessage(id);
        let guard = 0;
        while (!el && hasMore && guard < 20) {
            await loadHistory();
            el = findMessage(id);
            guard++;
        }
        if (el) {
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });
            el.classList.add('msg-flash');
            setTimeout(() => el.classList.remove('msg-flash'), 1600);
        } else {
            showToast('Сообщение не найдено в загруженной истории', false);
        }
    }

    function formatBytes(bytes) {
        if (bytes < 1024) return bytes + ' Б';
        if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' КБ';
        return (bytes / (1024 * 1024)).toFixed(1) + ' МБ';
    }

    function renderChips() {
        fileChips.innerHTML = '';
        selectedFiles.forEach((file, index) => {
            const chip = document.createElement('span');
            chip.className = 'file-chip';
            chip.innerHTML = '<span class="file-chip-name">' + esc(file.name) + '</span>' +
                '<span class="file-chip-size">' + formatBytes(file.size) + '</span>';
            const remove = document.createElement('button');
            remove.type = 'button';
            remove.className = 'file-chip-remove';
            remove.textContent = '×';
            remove.setAttribute('aria-label', 'Убрать ' + file.name);
            remove.addEventListener('click', () => {
                selectedFiles.splice(index, 1);
                renderChips();
            });
            chip.appendChild(remove);
            fileChips.appendChild(chip);
        });
    }

    function addFiles(files) {
        for (const file of files) {
            if (selectedFiles.length >= MAX_FILES) {
                showToast('Не больше ' + MAX_FILES + ' файлов в одном сообщении', false);
                break;
            }
            if (file.size > MAX_FILE_BYTES) {
                showToast('«' + file.name + '» больше 10 МБ — пропущен', false);
                continue;
            }
            if (file.size === 0) {
                showToast('«' + file.name + '» пустой — пропущен', false);
                continue;
            }
            selectedFiles.push(file);
        }
        renderChips();
    }

    function updateComposerState() {
        if (editState) {
            composerState.hidden = false;
            composerState.classList.add('editing');
            composerStateLabel.textContent = 'Редактирование';
            composerStatePreview.textContent = 'Измените текст и сохраните';
            sendBtn.classList.add('editing');
            sendBtn.title = 'Сохранить';
            attachBtn.disabled = true;
        } else if (replyState) {
            composerState.hidden = false;
            composerState.classList.remove('editing');
            composerStateLabel.textContent = 'Ответ · ' + replyState.author;
            composerStatePreview.textContent = replyState.preview;
            sendBtn.classList.remove('editing');
            sendBtn.title = 'Отправить';
            attachBtn.disabled = false;
        } else {
            composerState.hidden = true;
            composerState.classList.remove('editing');
            sendBtn.classList.remove('editing');
            sendBtn.title = 'Отправить';
            attachBtn.disabled = false;
        }
    }

    function clearComposer() {
        replyState = null;
        editState = null;
        messageInput.value = '';
        messageInput.style.height = 'auto';
        selectedFiles = [];
        renderChips();
        updateComposerState();
    }

    composerStateCancel.addEventListener('click', () => {
        if (editState) messageInput.value = '';
        replyState = null;
        editState = null;
        updateComposerState();
        messageInput.focus();
    });

    function currentPreview(el) {
        const text = el.querySelector('.msg-text');
        if (text && text.textContent.trim()) {
            const value = text.textContent.trim();
            return value.length <= 100 ? value : value.slice(0, 100) + '…';
        }
        const count = el.querySelectorAll('.msg-attachments > *').length;
        return count > 0 ? 'Вложение (' + count + ')' : '';
    }

    function startEdit(el) {
        replyState = null;
        editState = { id: el.dataset.id };
        const text = el.querySelector('.msg-text');
        messageInput.value = text ? text.textContent : '';
        updateComposerState();
        autoResize();
        messageInput.focus();
        const length = messageInput.value.length;
        messageInput.setSelectionRange(length, length);
    }

    function lastEditableOwnMessage() {
        const own = list.querySelectorAll('.msg-own');
        for (let i = own.length - 1; i >= 0; i--) {
            const el = own[i];
            if (el.dataset.deleted === 'true') continue;
            if (el.querySelector('[data-action="edit"]')) return el;
        }
        return null;
    }

    async function postAction(path, params) {
        const response = await fetch('/api/chats/' + encodeURIComponent(chatTag) + path, {
            method: 'POST',
            headers: {
                [csrfHeader]: csrfToken,
                'Content-Type': 'application/x-www-form-urlencoded'
            },
            body: new URLSearchParams(params || {}).toString()
        });
        if (!response.ok) throw new Error(await response.text());
        return response;
    }

    async function handleAction(button) {
        const el = button.closest('.msg');
        const id = el.dataset.id;
        const action = button.dataset.action;
        if (action === 'reply') {
            editState = null;
            replyState = { id, author: el.querySelector('.msg-author').textContent, preview: currentPreview(el) };
            updateComposerState();
            messageInput.focus();
            return;
        }
        if (action === 'edit') {
            startEdit(el);
            return;
        }
        button.disabled = true;
        try {
            if (action === 'delete-me') {
                const ok = await ConfirmDialog.ask({
                    title: 'Скрыть сообщение',
                    text: 'Сообщение исчезнет только из вашего списка сообщений. Отменить это будет нельзя.',
                    confirmLabel: 'Скрыть',
                    danger: true
                });
                if (!ok) return;
                await postAction('/messages/' + id + '/delete-for-me');
                el.remove();
                renderedIds.delete(id);
                showToast('Скрыто у вас', true);
            } else if (action === 'delete-all') {
                const ok = await ConfirmDialog.ask({
                    title: 'Удалить у всех',
                    text: 'Сообщение будет стёрто из чата у всех участников. Это необратимо.',
                    confirmLabel: 'Удалить',
                    danger: true
                });
                if (!ok) return;
                await postAction('/messages/' + id + '/delete-for-all');
                applyDeleted(id);
            }
        } catch (err) {
            showToast(err.message, false);
        } finally {
            button.disabled = false;
        }
    }

    async function send() {
        if (sending || composerLocked()) return;
        const content = messageInput.value.trim();
        sending = true;
        sendBtn.disabled = true;
        try {
            if (editState) {
                const response = await postAction('/messages/' + editState.id + '/edit', { content });
                applyEdit(await response.json());
                clearComposer();
            } else {
                if (!content && selectedFiles.length === 0) return;
                const formData = new FormData();
                formData.append('content', content);
                if (replyState) formData.append('replyToId', replyState.id);
                selectedFiles.forEach(file => formData.append('files', file));
                const response = await fetch('/api/chats/' + encodeURIComponent(chatTag) + '/messages', {
                    method: 'POST',
                    headers: { [csrfHeader]: csrfToken },
                    body: formData
                });
                if (!response.ok) throw new Error(await response.text());
                appendMessage(await response.json(), true);
                clearComposer();
            }
            messageInput.focus();
        } catch (err) {
            showToast('Не отправилось: ' + err.message, false);
        } finally {
            sending = false;
            sendBtn.disabled = false;
        }
    }

    function autoResize() {
        messageInput.style.height = 'auto';
        messageInput.style.height = Math.min(messageInput.scrollHeight, 140) + 'px';
    }

    function maybeSendTyping() {
        if (editState || composerLocked() || !messageInput.value.trim()) return;
        const now = Date.now();
        if (now - lastTypingSent < 2500) return;
        lastTypingSent = now;
        postAction('/typing').catch(() => {});
    }

    function markRead() {
        const now = Date.now();
        if (now - lastReadSent < 2000) return;
        lastReadSent = now;
        postAction('/read')
            .then(() => window.ChatList.markChatRead(chatTag))
            .catch(() => {});
    }

    function showTyping(name) {
        typingText.textContent = name + ' печатает…';
        typingIndicator.hidden = false;
        clearTimeout(typingHideTimer);
        typingHideTimer = setTimeout(() => { typingIndicator.hidden = true; }, 3000);
    }

    function setPresence(online) {
        if (!presence) return;
        presence.dataset.online = online;
        presence.querySelector('.presence-label').textContent = online ? 'в сети' : 'не в сети';
    }

    function applyLockState() {
        const locked = composerLocked();
        composer.hidden = locked;
        if (composerBlocked) composerBlocked.hidden = !(blockedByMe || blockedMe);
        if (composerMuted) {
            composerMuted.hidden = !muted;
            if (composerMutedText) {
                composerMutedText.textContent = mutePermanent
                    ? 'Вы замучены навсегда.'
                    : (mutedUntilLabel ? 'Вы замучены до ' + mutedUntilLabel + '.' : 'Вы замучены.');
            }
        }
        if (blockBtn) {
            composerBlockedText && (composerBlockedText.textContent = blockedByMe
                ? 'Вы заблокировали этого пользователя.'
                : 'Этот пользователь вас заблокировал.');
            unblockBtn.hidden = !blockedByMe;
            blockLabel.textContent = blockedByMe ? 'Разблокировать' : 'Заблокировать';
            blockBtn.title = blockedByMe ? 'Разблокировать пользователя' : 'Заблокировать пользователя';
            blockBtn.classList.toggle('is-blocked', blockedByMe);
        }
        if (!locked) messageInput.focus();
    }

    async function toggleBlock() {
        blockBtn.disabled = true;
        try {
            const response = await postAction(blockedByMe ? '/unblock' : '/block');
            const state = await response.json();
            blockedByMe = state.blockedByMe;
            blockedMe = state.blockedMe;
            applyLockState();
            showToast(blockedByMe ? 'Пользователь заблокирован' : 'Пользователь разблокирован', true);
        } catch (err) {
            showToast(err.message, false);
        } finally {
            blockBtn.disabled = false;
        }
    }

    if (blockBtn) blockBtn.addEventListener('click', toggleBlock);
    if (unblockBtn) unblockBtn.addEventListener('click', toggleBlock);

    if (deleteChatBtn) deleteChatBtn.addEventListener('click', async () => {
        const ok = await ConfirmDialog.ask({
            title: 'Удалить чат',
            text: 'Вся переписка и файлы будут удалены у обоих участников. Это необратимо.',
            confirmLabel: 'Удалить чат',
            danger: true
        });
        if (!ok) return;
        deleteChatBtn.disabled = true;
        try {
            const response = await fetch('/api/chats/' + encodeURIComponent(chatTag), {
                method: 'DELETE',
                headers: { [csrfHeader]: csrfToken }
            });
            if (!response.ok) throw new Error(await response.text());
            location.href = '/';
        } catch (err) {
            showToast(err.message, false);
            deleteChatBtn.disabled = false;
        }
    });

    messageInput.addEventListener('input', () => {
        autoResize();
        maybeSendTyping();
    });
    messageInput.addEventListener('keydown', e => {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            send();
            return;
        }
        if (e.key === 'Escape' && (replyState || editState)) {
            replyState = null;
            editState = null;
            updateComposerState();
            return;
        }
        if (e.key === 'ArrowUp' && !editState && !composerLocked() && messageInput.value === '') {
            const target = lastEditableOwnMessage();
            if (target) {
                e.preventDefault();
                startEdit(target);
            }
        }
    });
    sendBtn.addEventListener('click', send);
    attachBtn.addEventListener('click', () => fileInput.click());
    fileInput.addEventListener('change', () => {
        addFiles(Array.from(fileInput.files));
        fileInput.value = '';
    });
    if (loadMoreBtn) loadMoreBtn.addEventListener('click', loadHistory);
    viewport.addEventListener('scroll', () => {
        if (viewport.scrollTop < 60 && hasMore && !loadingHistory) loadHistory();
    }, { passive: true });
    window.addEventListener('focus', markRead);

    panel.addEventListener('dragenter', e => {
        e.preventDefault();
        if (composerLocked()) return;
        dragDepth++;
        dropOverlay.hidden = false;
    });
    panel.addEventListener('dragover', e => e.preventDefault());
    panel.addEventListener('dragleave', e => {
        e.preventDefault();
        dragDepth = Math.max(0, dragDepth - 1);
        if (dragDepth === 0) dropOverlay.hidden = true;
    });
    panel.addEventListener('drop', e => {
        e.preventDefault();
        dragDepth = 0;
        dropOverlay.hidden = true;
        if (composerLocked()) return;
        if (e.dataTransfer && e.dataTransfer.files.length) addFiles(Array.from(e.dataTransfer.files));
    });

    list.addEventListener('click', e => {
        const action = e.target.closest('.msg-action');
        if (action) {
            handleAction(action);
            return;
        }
        const quote = e.target.closest('.msg-reply-quote');
        if (quote) {
            if (quote.classList.contains('is-deleted')) {
                showToast('Сообщение было удалено', false);
                return;
            }
            jumpToMessage(quote.dataset.replyId);
            return;
        }
        const photo = e.target.closest('.att-photo');
        if (photo) {
            e.preventDefault();
            lightboxImg.src = photo.getAttribute('href');
            lightbox.hidden = false;
        }
    });
    lightboxClose.addEventListener('click', () => { lightbox.hidden = true; lightboxImg.src = ''; });
    lightbox.addEventListener('click', e => {
        if (e.target === lightbox) { lightbox.hidden = true; lightboxImg.src = ''; }
    });

    function setWsState(state, label) {
        wsStatus.dataset.state = state;
        wsStatus.querySelector('.ws-label').textContent = label;
    }

    function handleEvent(event) {
        const payload = event.payload;
        switch (event.type) {
            case 'MESSAGE':
                if (payload.chatTag === chatTag) {
                    appendMessage(payload, false);
                    if (document.visibilityState === 'visible') markRead();
                }
                break;
            case 'MESSAGE_EDITED':
                if (payload.chatTag === chatTag) applyEdit(payload);
                break;
            case 'MESSAGE_DELETED':
                if (payload.chatTag === chatTag) applyDeleted(payload.id);
                break;
            case 'CHAT_DELETED':
                if (payload.chatTag === chatTag) location.href = '/';
                break;
            case 'BLOCK_STATE':
                if (payload.chatTag === chatTag) {
                    blockedByMe = payload.blockedByMe;
                    blockedMe = payload.blockedMe;
                    applyLockState();
                }
                break;
            case 'MUTE_STATE':
                if (payload.chatTag === chatTag) {
                    muted = payload.muted;
                    mutePermanent = payload.mutePermanent;
                    mutedUntilLabel = payload.mutedUntilLabel;
                    applyLockState();
                }
                break;
            case 'READ':
                if (payload.chatTag === chatTag && payload.readerTag !== currentTag) {
                    counterpartLastRead = payload.lastReadAt;
                    markReadChecks();
                }
                break;
            case 'TYPING':
                if (payload.chatTag === chatTag && payload.senderTag !== currentTag) showTyping(payload.senderName);
                break;
            case 'PRESENCE':
                if (counterpartTag && payload.userTag === counterpartTag) setPresence(payload.online);
                break;
        }
    }

    updateLoadMore();
    markReadChecks();
    applyLockState();
    scrollToBottom();
    window.ChatList.onStatus(setWsState);
    window.ChatList.onEvent(handleEvent);
    window.ChatList.markChatRead(chatTag);
    markRead();
    if (!composerLocked()) messageInput.focus();
})();