(() => {
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    const topbar = document.getElementById('topbar');
    if (topbar) {
        const onScroll = () => topbar.classList.toggle('scrolled', window.scrollY > 8);
        window.addEventListener('scroll', onScroll, { passive: true });
        onScroll();
    }

    const reveals = document.querySelectorAll('.reveal');
    if ('IntersectionObserver' in window && !reduced) {
        const io = new IntersectionObserver(entries => {
            entries.forEach(entry => {
                if (entry.isIntersecting) {
                    entry.target.classList.add('visible');
                    io.unobserve(entry.target);
                }
            });
        }, { threshold: 0.12 });
        reveals.forEach(el => io.observe(el));
    } else {
        reveals.forEach(el => el.classList.add('visible'));
    }

    const tip = document.createElement('div');
    tip.className = 'lw-tooltip';
    tip.setAttribute('role', 'tooltip');
    document.body.appendChild(tip);
    let timer = null;
    let target = null;

    function hide() {
        clearTimeout(timer);
        timer = null;
        target = null;
        tip.classList.remove('is-visible');
    }

    function show(el) {
        const text = el.textContent.trim();
        if (!text) return;
        tip.textContent = text;
        tip.classList.add('is-visible');
        const rect = el.getBoundingClientRect();
        const width = tip.offsetWidth;
        const height = tip.offsetHeight;
        const left = Math.min(Math.max(8, rect.left + rect.width / 2 - width / 2), window.innerWidth - width - 8);
        let top = rect.top - height - 10;
        if (top < 8) top = rect.bottom + 10;
        tip.style.left = left + 'px';
        tip.style.top = top + 'px';
    }

    function isTruncated(el) {
        return el.scrollWidth > el.clientWidth + 1;
    }

    function schedule(el) {
        clearTimeout(timer);
        target = el;
        timer = setTimeout(() => {
            if (target === el && isTruncated(el)) show(el);
        }, 450);
    }

    const selector = '.m-chat-name, .chat-header-title, .user-name, .user-tag';

    document.addEventListener('mouseover', e => {
        const el = e.target.closest(selector);
        if (el) {
            if (el !== target) schedule(el);
        } else if (target) {
            hide();
        }
    });
    document.addEventListener('mouseout', e => {
        if (target && !target.contains(e.relatedTarget)) hide();
    });
    document.addEventListener('focusin', e => {
        const el = e.target.closest(selector);
        if (el && isTruncated(el)) show(el);
    });
    document.addEventListener('focusout', hide);
    document.addEventListener('click', hide);
    document.addEventListener('keydown', e => {
        if (e.key === 'Escape') hide();
    });
    window.addEventListener('scroll', hide, true);
    window.addEventListener('resize', hide);

    window.ConfirmDialog = (() => {
        const backdrop = document.getElementById('confirm-modal');
        if (!backdrop) {
            return { ask: options => Promise.resolve(window.confirm(options.text || options.title || '')) };
        }
        const titleEl = document.getElementById('confirm-title');
        const textEl = document.getElementById('confirm-text');
        const okBtn = document.getElementById('confirm-ok');
        const cancelBtn = document.getElementById('confirm-cancel');
        const iconEl = document.getElementById('confirm-icon');
        let resolver = null;
        let lastFocused = null;

        function onKey(e) {
            if (e.key === 'Escape') {
                e.stopPropagation();
                close(false);
            }
        }

        function close(result) {
            backdrop.hidden = true;
            document.removeEventListener('keydown', onKey, true);
            if (lastFocused && document.contains(lastFocused)) lastFocused.focus();
            lastFocused = null;
            if (resolver) resolver(result);
            resolver = null;
        }

        function ask(options) {
            return new Promise(resolve => {
                resolver = resolve;
                lastFocused = document.activeElement;
                titleEl.textContent = options.title || 'Подтвердите действие';
                textEl.textContent = options.text || '';
                okBtn.textContent = options.confirmLabel || 'Подтвердить';
                iconEl.classList.toggle('modal-icon-danger', options.danger !== false);
                backdrop.hidden = false;
                document.addEventListener('keydown', onKey, true);
                okBtn.focus();
            });
        }

        okBtn.addEventListener('click', () => close(true));
        cancelBtn.addEventListener('click', () => close(false));
        backdrop.addEventListener('click', e => {
            if (e.target === backdrop) close(false);
        });

        return { ask };
    })();
})();