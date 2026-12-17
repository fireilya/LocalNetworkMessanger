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

    const avatarInput = document.getElementById('avatar-input');
    const avatarLabel = document.querySelector('.profile-avatar');
    const avatarError = document.getElementById('avatar-error');
    if (avatarInput && avatarLabel) {
        avatarInput.addEventListener('change', () => {
            const file = avatarInput.files[0];
            if (!file) return;
            if (file.size > 5 * 1024 * 1024) {
                avatarError.textContent = 'Файл больше 5 МБ — выберите другой';
                avatarError.hidden = false;
                avatarInput.value = '';
                return;
            }
            if (!file.type.startsWith('image/')) {
                avatarError.textContent = 'Нужна картинка';
                avatarError.hidden = false;
                avatarInput.value = '';
                return;
            }
            avatarError.hidden = true;
            const reader = new FileReader();
            reader.onload = () => {
                let img = document.getElementById('avatar-preview-img');
                const initial = document.getElementById('avatar-preview-initial');
                if (initial) initial.remove();
                if (!img) {
                    img = document.createElement('img');
                    img.id = 'avatar-preview-img';
                    img.alt = '';
                    avatarLabel.prepend(img);
                }
                img.src = reader.result;
            };
            reader.readAsDataURL(file);
        });
    }

    const passwordForm = document.getElementById('password-form');
    if (passwordForm) {
        const newPassword = document.getElementById('newPassword');
        const confirmPassword = document.getElementById('confirmPassword');
        const matchError = document.getElementById('password-match-error');
        passwordForm.addEventListener('submit', e => {
            if (newPassword.value !== confirmPassword.value) {
                e.preventDefault();
                matchError.hidden = false;
                confirmPassword.closest('.input-wrap').classList.add('is-invalid');
                confirmPassword.focus();
            }
        });
        confirmPassword.addEventListener('input', () => {
            matchError.hidden = true;
            confirmPassword.closest('.input-wrap').classList.remove('is-invalid');
        });
    }
})();