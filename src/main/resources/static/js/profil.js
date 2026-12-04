document.addEventListener('DOMContentLoaded', function () {
    const fileInput = document.getElementById('photoFile');
    const previewImg = document.getElementById('avatarPreviewImg');
    const fallbackIcon = document.getElementById('avatarFallbackIcon');
    const photoError = document.getElementById('photoClientError');

    const form = document.getElementById('form-profil');
    const pwdInput = document.getElementById('nouveauMotDePasse');
    const confirmInput = document.getElementById('confirmerMotDePasse');
    const pwdError = document.getElementById('passwordClientError');

    const MAX_SIZE_BYTES = 2 * 1024 * 1024; // 2 Mo
    const ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

    function resetPreviewToInitial() {
        if (!previewImg || !fallbackIcon) return;
        const initialSrc = previewImg.getAttribute('data-initial-src');
        if (initialSrc) {
            previewImg.src = initialSrc;
            previewImg.style.display = 'block';
            fallbackIcon.style.display = 'none';
        } else {
            previewImg.removeAttribute('src');
            previewImg.style.display = 'none';
            fallbackIcon.style.display = 'flex';
        }
    }

    // 1. Prévisualisation et validation de la photo de profil
    if (fileInput) {
        fileInput.addEventListener('change', function () {
            if (photoError) {
                photoError.style.display = 'none';
                photoError.textContent = '';
            }

            const file = this.files && this.files[0];
            if (!file) {
                resetPreviewToInitial();
                return;
            }

            if (!ALLOWED_TYPES.includes(file.type)) {
                if (photoError) {
                    photoError.textContent = 'Format invalide (JPG, PNG ou WebP uniquement).';
                    photoError.style.display = 'block';
                }
                this.value = '';
                resetPreviewToInitial();
                return;
            }

            if (file.size > MAX_SIZE_BYTES) {
                if (photoError) {
                    photoError.textContent = 'Fichier trop lourd (max 2 Mo).';
                    photoError.style.display = 'block';
                }
                this.value = '';
                resetPreviewToInitial();
                return;
            }

            const objectUrl = URL.createObjectURL(file);
            if (previewImg && fallbackIcon) {
                previewImg.src = objectUrl;
                previewImg.style.display = 'block';
                fallbackIcon.style.display = 'none';
            }
        });
    }

    // 2. Boutons "œil" pour afficher / masquer les mots de passe
    document.querySelectorAll('[data-toggle-pwd]').forEach(function (btn) {
        btn.addEventListener('click', function () {
            const targetId = this.getAttribute('data-toggle-pwd');
            const input = document.getElementById(targetId);
            if (!input) return;
            input.type = (input.type === 'password') ? 'text' : 'password';
        });
    });

    // 3. Vérification des mots de passe avant soumission
    if (form && pwdInput && confirmInput) {
        form.addEventListener('submit', function (e) {
            if (pwdError) {
                pwdError.style.display = 'none';
                pwdError.textContent = '';
            }

            const pwd = pwdInput.value;
            const confirm = confirmInput.value;

            if (pwd || confirm) {
                if (pwd.length < 8) {
                    e.preventDefault();
                    if (pwdError) {
                        pwdError.textContent = 'Le nouveau mot de passe doit contenir au moins 8 caractères.';
                        pwdError.style.display = 'block';
                    }
                    return;
                }
                if (pwd !== confirm) {
                    e.preventDefault();
                    if (pwdError) {
                        pwdError.textContent = 'Les deux mots de passe ne correspondent pas.';
                        pwdError.style.display = 'block';
                    }
                }
            }
        });
    }
});