(() => {
    'use strict';

    function normalizarCaminho(url) {
        return url.pathname.replace(/;jsessionid=[^/;]+/gi, '').replace(/\/$/, '');
    }

    function inicializarMenu() {
        const sidebar = document.getElementById('menuLateral');
        if (!sidebar) return;

        const paginaAtual = new URL(window.location.href);
        const caminhoAtual = normalizarCaminho(paginaAtual);

        for (const link of sidebar.querySelectorAll('a.sidebar-link[href]')) {
            const destino = new URL(link.href);
            const paginasRelacionadas = (link.dataset.menuPages || '').split(/\s+/).filter(Boolean);
            const paginas = [destino, ...paginasRelacionadas.map(pagina => new URL(pagina, destino))];
            const ativo = paginas.some(pagina => pagina.origin === paginaAtual.origin
                && normalizarCaminho(pagina) === caminhoAtual);

            link.classList.toggle('is-active', ativo);
            if (ativo) {
                link.setAttribute('aria-current', 'page');
            } else {
                link.removeAttribute('aria-current');
            }
        }

        const toggle = document.querySelector('.menu-toggle');
        if (toggle) {
            sidebar.addEventListener('shown.bs.offcanvas', () => toggle.setAttribute('aria-expanded', 'true'));
            sidebar.addEventListener('hidden.bs.offcanvas', () => toggle.setAttribute('aria-expanded', 'false'));
        }
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', inicializarMenu);
    } else {
        inicializarMenu();
    }
})();
