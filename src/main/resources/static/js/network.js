(() => {
    const canvas = document.getElementById('network-canvas');
    if (!canvas || !canvas.getContext) return;
    const ctx = canvas.getContext('2d');
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    const COLORS = ['34,211,238', '79,124,255', '244,63,142'];
    const pointer = { x: -9999, y: -9999 };
    let width = 0, height = 0, nodes = [], rafId = null, running = false;

    function seed() {
        const count = Math.max(24, Math.min(110, Math.floor(width * height / 16000)));
        nodes = Array.from({ length: count }, () => ({
            x: Math.random() * width,
            y: Math.random() * height,
            vx: (Math.random() - 0.5) * 0.35,
            vy: (Math.random() - 0.5) * 0.35,
            r: Math.random() * 1.8 + 0.8,
            c: COLORS[Math.floor(Math.random() * COLORS.length)]
        }));
    }

    function resize() {
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        width = canvas.clientWidth;
        height = canvas.clientHeight;
        canvas.width = Math.floor(width * dpr);
        canvas.height = Math.floor(height * dpr);
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        seed();
        if (reduced) drawFrame();
    }

    function step() {
        for (const n of nodes) {
            n.x += n.vx;
            n.y += n.vy;
            if (n.x < -20) n.x = width + 20;
            if (n.x > width + 20) n.x = -20;
            if (n.y < -20) n.y = height + 20;
            if (n.y > height + 20) n.y = -20;
            const dx = pointer.x - n.x, dy = pointer.y - n.y;
            if (dx * dx + dy * dy < 22500) {
                n.x += dx * 0.0015;
                n.y += dy * 0.0015;
            }
        }
    }

    function drawFrame() {
        ctx.clearRect(0, 0, width, height);
        const linkDist = Math.min(170, Math.max(110, width / 7));
        for (let i = 0; i < nodes.length; i++) {
            for (let j = i + 1; j < nodes.length; j++) {
                const a = nodes[i], b = nodes[j];
                const dx = a.x - b.x, dy = a.y - b.y;
                const d2 = dx * dx + dy * dy;
                if (d2 < linkDist * linkDist) {
                    const alpha = (1 - Math.sqrt(d2) / linkDist) * 0.32;
                    ctx.strokeStyle = 'rgba(' + a.c + ',' + alpha.toFixed(3) + ')';
                    ctx.lineWidth = 1;
                    ctx.beginPath();
                    ctx.moveTo(a.x, a.y);
                    ctx.lineTo(b.x, b.y);
                    ctx.stroke();
                }
            }
        }
        for (const n of nodes) {
            ctx.fillStyle = 'rgba(' + n.c + ',0.9)';
            ctx.beginPath();
            ctx.arc(n.x, n.y, n.r, 0, Math.PI * 2);
            ctx.fill();
        }
    }

    function loop() {
        if (!running) return;
        step();
        drawFrame();
        rafId = requestAnimationFrame(loop);
    }

    function start() {
        if (reduced || running) return;
        running = true;
        loop();
    }

    function stop() {
        running = false;
        if (rafId !== null) cancelAnimationFrame(rafId);
        rafId = null;
    }

    window.addEventListener('resize', resize);
    window.addEventListener('pointermove', e => {
        pointer.x = e.clientX;
        pointer.y = e.clientY;
    });
    document.addEventListener('visibilitychange', () => {
        if (document.hidden) stop(); else start();
    });

    resize();
    if (reduced) drawFrame(); else start();
})();