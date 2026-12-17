(() => {
    document.querySelectorAll('.toggle-password').forEach(btn => {
        btn.addEventListener('click', () => {
            const input = document.getElementById(btn.dataset.target);
            if (!input) return;
            const show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            btn.classList.toggle('is-visible', show);
            btn.setAttribute('aria-label', show ? 'Скрыть пароль' : 'Показать пароль');
        });
    });

    const tagInput = document.getElementById('tag');
    const tagPreview = document.getElementById('tag-preview');
    if (tagInput && tagPreview) {
        const render = () => {
            tagPreview.textContent = '@' + (tagInput.value.trim() || 'ваш-тег');
        };
        tagInput.addEventListener('input', render);
        render();
    }

    const password = document.getElementById('password');
    const meter = document.getElementById('strength-meter');
    const meterLabel = document.getElementById('strength-label');
    if (password && meter && meterLabel) {
        const levels = ['Слишком простой', 'Слабый', 'Нормальный', 'Крепкий', 'Отличный'];
        password.addEventListener('input', () => {
            const v = password.value;
            let score = 0;
            if (v.length >= 6) score++;
            if (v.length >= 10) score++;
            if (/[A-ZА-Я]/.test(v) && /[a-zа-я]/.test(v)) score++;
            if (/\d/.test(v) && /[^A-Za-zА-Яа-я0-9]/.test(v)) score++;
            meter.dataset.score = String(score);
            meterLabel.textContent = v ? levels[score] : '';
        });
    }

    const registerForm = document.getElementById('register-form');
    if (registerForm && password) {
        const confirm = document.getElementById('confirm');
        const confirmError = document.getElementById('confirm-error');
        registerForm.addEventListener('submit', e => {
            if (confirm && password.value !== confirm.value) {
                e.preventDefault();
                confirmError.hidden = false;
                confirm.closest('.input-wrap').classList.add('is-invalid');
                confirm.focus();
            }
        });
        if (confirm) {
            confirm.addEventListener('input', () => {
                confirmError.hidden = true;
                confirm.closest('.input-wrap').classList.remove('is-invalid');
            });
        }
    }

    document.querySelectorAll('.auth-form').forEach(form => {
        form.addEventListener('submit', e => {
            if (e.defaultPrevented || !form.checkValidity()) return;
            const btn = form.querySelector('.btn-primary');
            if (!btn) return;
            btn.classList.add('is-loading');
            btn.disabled = true;
            setTimeout(() => {
                btn.disabled = false;
                btn.classList.remove('is-loading');
            }, 4000);
        });
    });
})();