import { makeId } from './utils.js';

const PDFJS_URL = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.9.155/pdf.min.mjs';
const PDFJS_WORKER = 'https://cdnjs.cloudflare.com/ajax/libs/pdf.js/4.9.155/pdf.worker.min.mjs';

/**
 * Renders the requested page of a PDF File/Blob to a PNG Blob (so Android & Web share crisp raster blueprints).
 */
export async function renderPdfPageToPng(fileOrBlob, pageNumber = 1, maxDim = 2048) {
  const pdfjs = await import(PDFJS_URL);
  pdfjs.GlobalWorkerOptions.workerSrc = PDFJS_WORKER;
  const buf = await fileOrBlob.arrayBuffer();
  const pdf = await pdfjs.getDocument({ data: buf }).promise;
  const safePage = Math.max(1, Math.min(pageNumber, pdf.numPages));
  const page = await pdf.getPage(safePage);
  const rawVp = page.getViewport({ scale: 1 });
  const scale = Math.min(2.2, maxDim / Math.max(rawVp.width, rawVp.height));
  const vp = page.getViewport({ scale });
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(vp.width);
  canvas.height = Math.round(vp.height);
  const ctx = canvas.getContext('2d');
  ctx.fillStyle = '#FFFFFF';
  ctx.fillRect(0, 0, canvas.width, canvas.height);
  await page.render({ canvasContext: ctx, viewport: vp }).promise;
  const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/png'));
  return { blob, pageCount: pdf.numPages };
}

/**
 * Interactive Blueprint Canvas Editor supporting Pan/Zoom, Line markings, Issue pins,
 * Select/Delete, Undo/Redo, and real-time coordinate parity with Android (world coords).
 */
export class BlueprintEditor {
  constructor(canvas, callbacks) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.cb = callbacks || {};

    this.image = null;
    this.imageUrl = '';
    this.worldWidth = 1600;
    this.worldHeight = 1000;

    this.scale = 1;
    this.offsetX = 0;
    this.offsetY = 0;

    this.tool = 'line'; // 'pan' | 'line' | 'select' | 'issue'
    this.activeStatusId = 'trunking';
    this.strokeWidth = 14;
    this.statuses = [];
    this.markings = [];
    this.issues = [];
    this.sheetId = '';
    this.selectedMarkingId = null;

    this.undoStack = [];
    this.redoStack = [];

    this.isDragging = false;
    this.dragMode = null; // 'pan' | 'draw'
    this.panStart = null;
    this.drawStart = null;
    this.drawCurrent = null;
    this.pointers = new Map();
    this.lastPinchDist = null;

    this._bindEvents();
    this.resize();
  }

  setState({ sheetId, blueprintUrl, statuses, markings, issues, tool, activeStatusId, strokeWidth }) {
    const sheetChanged = sheetId !== this.sheetId;
    this.sheetId = sheetId || '';
    if (statuses) this.statuses = statuses;
    if (Array.isArray(markings)) this.markings = markings.slice();
    if (Array.isArray(issues)) this.issues = issues.slice();
    if (tool) this.tool = tool;
    if (activeStatusId) this.activeStatusId = activeStatusId;
    if (strokeWidth) this.strokeWidth = strokeWidth;

    if (blueprintUrl !== this.imageUrl) {
      this.imageUrl = blueprintUrl || '';
      if (!this.imageUrl) {
        this.image = null;
        this.worldWidth = 1600;
        this.worldHeight = 1000;
        this.fitToView();
      } else {
        const img = new Image();
        if (this.imageUrl.startsWith('http://') || this.imageUrl.startsWith('https://')) {
          img.crossOrigin = 'anonymous';
        }
        img.onload = () => {
          this.image = img;
          this.worldWidth = img.naturalWidth || 1600;
          this.worldHeight = img.naturalHeight || 1000;
          this.fitToView();
          this.render();
        };
        img.onerror = () => {
          this.image = null;
          this.render();
        };
        img.src = this.imageUrl;
      }
    } else if (sheetChanged) {
      this.fitToView();
    }
    this.render();
  }

  resize() {
    const rect = this.canvas.parentElement?.getBoundingClientRect();
    const w = Math.max(300, Math.floor(rect?.width || window.innerWidth));
    const h = Math.max(320, Math.floor(rect?.height || 460));
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    this.canvas.width = w * dpr;
    this.canvas.height = h * dpr;
    this.canvas.style.width = `${w}px`;
    this.canvas.style.height = `${h}px`;
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    this.viewW = w;
    this.viewH = h;
    if (this.offsetX === 0 && this.offsetY === 0) {
      this.fitToView();
    }
    this.render();
  }

  fitToView() {
    const pad = 24;
    const sx = (this.viewW - pad * 2) / this.worldWidth;
    const sy = (this.viewH - pad * 2) / this.worldHeight;
    this.scale = Math.max(0.15, Math.min(sx, sy, 2));
    this.offsetX = (this.viewW - this.worldWidth * this.scale) / 2;
    this.offsetY = (this.viewH - this.worldHeight * this.scale) / 2;
  }

  zoomBy(factor, cx = this.viewW / 2, cy = this.viewH / 2) {
    const next = Math.max(0.15, Math.min(6, this.scale * factor));
    const worldX = (cx - this.offsetX) / this.scale;
    const worldY = (cy - this.offsetY) / this.scale;
    this.scale = next;
    this.offsetX = cx - worldX * this.scale;
    this.offsetY = cy - worldY * this.scale;
    this.render();
  }

  screenToWorld(x, y) {
    return {
      x: (x - this.offsetX) / this.scale,
      y: (y - this.offsetY) / this.scale
    };
  }

  statusColor(statusId) {
    const found = this.statuses.find((s) => s.id === statusId);
    return found?.colorHex || '#10B981';
  }

  pushUndo() {
    this.undoStack.push(JSON.parse(JSON.stringify(this.markings)));
    if (this.undoStack.length > 40) this.undoStack.shift();
    this.redoStack = [];
  }

  undo() {
    if (!this.undoStack.length) return;
    this.redoStack.push(JSON.parse(JSON.stringify(this.markings)));
    this.markings = this.undoStack.pop();
    this.selectedMarkingId = null;
    this.cb.onMarkingsChange?.(this.markings.slice());
    this.render();
  }

  redo() {
    if (!this.redoStack.length) return;
    this.undoStack.push(JSON.parse(JSON.stringify(this.markings)));
    this.markings = this.redoStack.pop();
    this.selectedMarkingId = null;
    this.cb.onMarkingsChange?.(this.markings.slice());
    this.render();
  }

  deleteSelected() {
    if (!this.selectedMarkingId) return;
    this.pushUndo();
    this.markings = this.markings.filter((m) => m.id !== this.selectedMarkingId);
    this.selectedMarkingId = null;
    this.cb.onMarkingsChange?.(this.markings.slice());
    this.render();
  }

  _distToSegment(p, a, b) {
    const dx = b.x - a.x;
    const dy = b.y - a.y;
    const len2 = dx * dx + dy * dy;
    if (len2 === 0) return Math.hypot(p.x - a.x, p.y - a.y);
    let t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / len2;
    t = Math.max(0, Math.min(1, t));
    return Math.hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy));
  }

  _getPointerPos(e) {
    const r = this.canvas.getBoundingClientRect();
    return { x: e.clientX - r.left, y: e.clientY - r.top };
  }

  _bindEvents() {
    this.canvas.addEventListener('pointerdown', (e) => {
      this.canvas.setPointerCapture(e.pointerId);
      const pos = this._getPointerPos(e);
      this.pointers.set(e.pointerId, pos);

      if (this.pointers.size === 2) {
        const pts = Array.from(this.pointers.values());
        this.lastPinchDist = Math.hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y);
        this.dragMode = null;
        return;
      }

      const world = this.screenToWorld(pos.x, pos.y);
      if (this.tool === 'pan') {
        this.dragMode = 'pan';
        this.panStart = { x: pos.x, y: pos.y, ox: this.offsetX, oy: this.offsetY };
      } else if (this.tool === 'line') {
        this.dragMode = 'draw';
        this.drawStart = world;
        this.drawCurrent = world;
      } else if (this.tool === 'issue') {
        this.cb.onPlaceIssuePin?.({ x: Math.round(world.x), y: Math.round(world.y) });
      } else if (this.tool === 'select') {
        // Check issue pins first
        const hitIssue = this.issues.find((iss) => {
          if (iss.sheetId && iss.sheetId !== this.sheetId) return false;
          if (!iss.marker) return false;
          return Math.hypot(iss.marker.x - world.x, iss.marker.y - world.y) <= 28 / this.scale;
        });
        if (hitIssue) {
          this.cb.onSelectIssue?.(hitIssue);
          return;
        }
        const sheetMarkings = this.markings.filter((m) => !m.sheetId || m.sheetId === this.sheetId);
        let best = null;
        let bestDist = Math.max(20, 18 / this.scale);
        for (const m of sheetMarkings) {
          const d = this._distToSegment(world, m.start, m.end);
          if (d < bestDist) {
            bestDist = d;
            best = m;
          }
        }
        this.selectedMarkingId = best?.id || null;
        this.cb.onSelectionChange?.(this.selectedMarkingId);
        this.render();
      }
    });

    this.canvas.addEventListener('pointermove', (e) => {
      if (!this.pointers.has(e.pointerId)) return;
      const pos = this._getPointerPos(e);
      this.pointers.set(e.pointerId, pos);

      if (this.pointers.size === 2) {
        const pts = Array.from(this.pointers.values());
        const dist = Math.hypot(pts[1].x - pts[0].x, pts[1].y - pts[0].y);
        if (this.lastPinchDist) {
          const cx = (pts[0].x + pts[1].x) / 2;
          const cy = (pts[0].y + pts[1].y) / 2;
          this.zoomBy(dist / this.lastPinchDist, cx, cy);
        }
        this.lastPinchDist = dist;
        return;
      }

      if (this.dragMode === 'pan' && this.panStart) {
        this.offsetX = this.panStart.ox + (pos.x - this.panStart.x);
        this.offsetY = this.panStart.oy + (pos.y - this.panStart.y);
        this.render();
      } else if (this.dragMode === 'draw' && this.drawStart) {
        this.drawCurrent = this.screenToWorld(pos.x, pos.y);
        this.render();
      }
    });

    const endPointer = (e) => {
      this.pointers.delete(e.pointerId);
      if (this.pointers.size < 2) this.lastPinchDist = null;
      if (this.dragMode === 'draw' && this.drawStart && this.drawCurrent) {
        const len = Math.hypot(this.drawCurrent.x - this.drawStart.x, this.drawCurrent.y - this.drawStart.y);
        if (len >= 12) {
          this.pushUndo();
          this.markings.push({
            id: makeId('m'),
            sheetId: this.sheetId,
            statusId: this.activeStatusId,
            width: this.strokeWidth,
            start: { x: Math.round(this.drawStart.x), y: Math.round(this.drawStart.y) },
            end: { x: Math.round(this.drawCurrent.x), y: Math.round(this.drawCurrent.y) }
          });
          this.cb.onMarkingsChange?.(this.markings.slice());
        }
      }
      this.dragMode = null;
      this.panStart = null;
      this.drawStart = null;
      this.drawCurrent = null;
      this.render();
    };
    this.canvas.addEventListener('pointerup', endPointer);
    this.canvas.addEventListener('pointercancel', endPointer);

    this.canvas.addEventListener('wheel', (e) => {
      e.preventDefault();
      const pos = this._getPointerPos(e);
      this.zoomBy(e.deltaY < 0 ? 1.12 : 0.89, pos.x, pos.y);
    }, { passive: false });
  }

  render() {
    const ctx = this.ctx;
    ctx.clearRect(0, 0, this.viewW, this.viewH);
    ctx.fillStyle = '#0F172A';
    ctx.fillRect(0, 0, this.viewW, this.viewH);

    ctx.save();
    ctx.translate(this.offsetX, this.offsetY);
    ctx.scale(this.scale, this.scale);

    // Blueprint background
    ctx.fillStyle = '#FFFFFF';
    ctx.fillRect(0, 0, this.worldWidth, this.worldHeight);
    if (this.image) {
      ctx.drawImage(this.image, 0, 0, this.worldWidth, this.worldHeight);
    } else {
      ctx.strokeStyle = '#E2E8F0';
      ctx.lineWidth = 1;
      for (let x = 0; x <= this.worldWidth; x += 80) {
        ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, this.worldHeight); ctx.stroke();
      }
      for (let y = 0; y <= this.worldHeight; y += 80) {
        ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(this.worldWidth, y); ctx.stroke();
      }
      ctx.fillStyle = '#64748B';
      ctx.font = 'bold 28px system-ui, sans-serif';
      ctx.textAlign = 'center';
      ctx.fillText('Belum ada denah diunggah — klik "Upload Denah (IMG/PDF)"', this.worldWidth / 2, this.worldHeight / 2);
    }

    // Trunking line markings
    const sheetMarkings = this.markings.filter((m) => !m.sheetId || m.sheetId === this.sheetId);
    for (const m of sheetMarkings) {
      const selected = m.id === this.selectedMarkingId;
      ctx.lineCap = 'round';
      if (selected) {
        ctx.strokeStyle = '#0F172A';
        ctx.lineWidth = (m.width || 14) + 10;
        ctx.beginPath();
        ctx.moveTo(m.start.x, m.start.y);
        ctx.lineTo(m.end.x, m.end.y);
        ctx.stroke();
      }
      ctx.strokeStyle = this.statusColor(m.statusId);
      ctx.globalAlpha = 0.85;
      ctx.lineWidth = m.width || 14;
      ctx.beginPath();
      ctx.moveTo(m.start.x, m.start.y);
      ctx.lineTo(m.end.x, m.end.y);
      ctx.stroke();
      ctx.globalAlpha = 1;
    }

    // Active drag preview
    if (this.dragMode === 'draw' && this.drawStart && this.drawCurrent) {
      ctx.strokeStyle = this.statusColor(this.activeStatusId);
      ctx.globalAlpha = 0.65;
      ctx.lineCap = 'round';
      ctx.lineWidth = this.strokeWidth;
      ctx.beginPath();
      ctx.moveTo(this.drawStart.x, this.drawStart.y);
      ctx.lineTo(this.drawCurrent.x, this.drawCurrent.y);
      ctx.stroke();
      ctx.globalAlpha = 1;
    }

    // Issue pins
    const pinR = 20 / Math.max(0.5, Math.min(this.scale, 1.5));
    for (const iss of this.issues) {
      if (iss.sheetId && iss.sheetId !== this.sheetId) continue;
      if (!iss.marker) continue;
      const color = iss.severity === 'Critical' ? '#DC2626'
        : iss.severity === 'High' ? '#EA580C'
          : iss.severity === 'Medium' ? '#D97706' : '#0284C7';
      ctx.fillStyle = color;
      ctx.strokeStyle = '#FFFFFF';
      ctx.lineWidth = 4 / Math.max(0.5, Math.min(this.scale, 1.5));
      ctx.beginPath();
      ctx.arc(iss.marker.x, iss.marker.y, pinR, 0, Math.PI * 2);
      ctx.fill();
      ctx.stroke();

      ctx.fillStyle = '#FFFFFF';
      ctx.font = `bold ${Math.round(pinR * 0.75)}px system-ui, sans-serif`;
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText('!', iss.marker.x, iss.marker.y + 1);
    }

    ctx.restore();
  }
}
