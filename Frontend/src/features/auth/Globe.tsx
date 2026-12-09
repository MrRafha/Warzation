import { useEffect, useRef, useState } from "react";

/**
 * Globo 3D pontilhado (estilo radar) do login no PC, feito com cobe em WebGL.
 * Os pontos dourados são as regiões do mapa; o Nordeste é o primeiro.
 * Sem WebGL, mostra só um aviso.
 */
export const REGIOES: [number, number][] = [
  [-5.09, -42.8], [-7.08, -41.47], [-3.73, -38.52], [-3.69, -40.35], [-7.23, -39.31],
  [-5.79, -35.21], [-5.19, -37.34], [-7.12, -34.86], [-7.23, -35.88], [-8.05, -34.88],
  [-9.39, -40.5], [-9.67, -35.73], [-9.75, -36.66], [-10.91, -37.07], [-10.68, -37.42],
  [-12.97, -38.5], [-12.27, -38.97], [-14.86, -40.84], [-2.53, -44.3], [-5.52, -47.49],
  [-6.75, -43.02], [-11.3, -41.86],
];

export function Globe() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const [noGl, setNoGl] = useState(false);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) {
      return;
    }
    let destroyed = false;
    let globe: { destroy: () => void } | null = null;
    const still = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches ?? false;
    const light = document.documentElement.dataset.theme === "light";
    let phi = 5.6;
    import("cobe")
      .then(({ default: createGlobe }) => {
        if (destroyed) {
          return;
        }
        const size = canvas.offsetWidth || 900;
        try {
          globe = createGlobe(canvas, {
            devicePixelRatio: 2,
            width: size * 2,
            height: size * 2,
            phi,
            theta: -0.4,
            dark: light ? 0 : 1,
            diffuse: 1.2,
            mapSamples: 16000,
            mapBrightness: light ? 2 : 4,
            baseColor: light ? [0.75, 0.82, 0.8] : [0.16, 0.36, 0.42],
            markerColor: [0.83, 0.65, 0.16],
            glowColor: light ? [0.9, 0.92, 0.9] : [0.1, 0.2, 0.22],
            markers: REGIOES.map((location) => ({ location, size: 0.045 })),
            onRender: (state) => {
              if (!still) {
                phi += 0.002;
              }
              state.phi = phi;
            },
          });
        } catch {
          setNoGl(true);
        }
      })
      .catch(() => setNoGl(true));
    return () => {
      destroyed = true;
      globe?.destroy();
    };
  }, []);

  return (
    <div className="auth-globe">
      <canvas ref={canvasRef} role="img" aria-label="Globo 3D pontilhado girando, com o Nordeste do Brasil brilhando" />
      {noGl && <p className="sm mut auth-globe-fallback">Globo 3D precisa de WebGL</p>}
    </div>
  );
}
