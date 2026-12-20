package seu.v2;

import java.util.*;
import seu.v2.ItemCatalog.ItemDef;
import seu.v2.ItemCatalog.Provenance;

/**
 * Unified 2D rectangular Tetris grid inventory used by BOTH raid backpacks (3x3..9x6)
 * and secure cases (1x2..3x4). Replaces the fragile four parallel safe arrays in Bell.java.
 */
public final class GridInventory {
    public record Piece(
        int uid,
        String itemKey,
        int x,
        int y,
        int rot,
        int usesLeft,
        Provenance provenance
    ) {
        public Piece withPos(int nx, int ny, int nrot) {
            return new Piece(uid, itemKey, nx, ny, nrot & 1, usesLeft, provenance);
        }

        public Piece withUses(int remaining) {
            return new Piece(uid, itemKey, x, y, rot, remaining, provenance);
        }
    }

    private final ItemCatalog catalog;
    private int cols;
    private int rows;
    private int nextUid;
    private final List<Piece> pieces = new ArrayList<>();

    public GridInventory(ItemCatalog catalog, int cols, int rows) {
        if (cols < 1 || rows < 1 || cols * rows > 54) {
            throw new IllegalArgumentException("Grid dimensions out of bitmask range: " + cols + "x" + rows);
        }
        this.catalog = catalog;
        this.cols = cols;
        this.rows = rows;
    }

    public int cols() { return cols; }
    public int rows() { return rows; }
    public int capacity() { return cols * rows; }
    public List<Piece> pieces() { return Collections.unmodifiableList(pieces); }

    public int spanW(String key, int rot) {
        ItemDef d = catalog.require(key);
        return (rot & 1) == 0 ? d.width() : d.height();
    }

    public int spanH(String key, int rot) {
        ItemDef d = catalog.require(key);
        return (rot & 1) == 0 ? d.height() : d.width();
    }

    public int turns(String key) {
        ItemDef d = catalog.require(key);
        return d.width() == d.height() ? 1 : 2;
    }

    public boolean fits(Piece candidate) {
        return fits(pieces, cols, rows, candidate);
    }

    private boolean fits(List<Piece> list, int wLim, int hLim, Piece a) {
        int w = spanW(a.itemKey(), a.rot());
        int h = spanH(a.itemKey(), a.rot());
        if (a.x() < 0 || a.y() < 0 || a.x() + w > wLim || a.y() + h > hLim) return false;
        for (Piece v : list) {
            if (v.uid() == a.uid()) continue;
            int vw = spanW(v.itemKey(), v.rot());
            int vh = spanH(v.itemKey(), v.rot());
            if (a.x() < v.x() + vw && a.x() + w > v.x() && a.y() < v.y() + vh && a.y() + h > v.y()) {
                return false;
            }
        }
        return true;
    }

    public Piece findByUid(int uid) {
        for (Piece p : pieces) if (p.uid() == uid) return p;
        return null;
    }

    public Piece atCell(int cx, int cy) {
        for (Piece p : pieces) {
            int w = spanW(p.itemKey(), p.rot());
            int h = spanH(p.itemKey(), p.rot());
            if (cx >= p.x() && cx < p.x() + w && cy >= p.y() && cy < p.y() + h) return p;
        }
        return null;
    }

    public Piece autoPlace(String itemKey, int usesLeft, Provenance prov) {
        int uid = ++nextUid;
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                for (int r = 0; r < turns(itemKey); r++) {
                    Piece cand = new Piece(uid, itemKey, x, y, r, usesLeft, prov);
                    if (fits(cand)) {
                        pieces.add(cand);
                        return cand;
                    }
                }
            }
        }
        // Fallback: try re-packing entire grid to accommodate the new piece
        List<Piece> trial = new ArrayList<>(pieces);
        Piece extra = new Piece(uid, itemKey, 0, 0, 0, usesLeft, prov);
        trial.add(extra);
        List<Piece> solved = solve(cols, rows, trial);
        if (solved != null) {
            pieces.clear();
            pieces.addAll(solved);
            return findByUid(uid);
        }
        nextUid--;
        return null;
    }

    public Piece placeAt(String itemKey, int x, int y, int rot, int usesLeft, Provenance prov) {
        int uid = ++nextUid;
        Piece cand = new Piece(uid, itemKey, x, y, rot & 1, usesLeft, prov);
        if (!fits(cand)) {
            nextUid--;
            return null;
        }
        pieces.add(cand);
        return cand;
    }

    public boolean move(int uid, int x, int y, int rot) {
        for (int i = 0; i < pieces.size(); i++) {
            Piece cur = pieces.get(i);
            if (cur.uid() != uid) continue;
            Piece moved = cur.withPos(x, y, turns(cur.itemKey()) == 1 ? 0 : (rot & 1));
            if (!fits(moved)) return false;
            pieces.set(i, moved);
            return true;
        }
        return false;
    }

    public Piece remove(int uid) {
        for (int i = 0; i < pieces.size(); i++) {
            if (pieces.get(i).uid() == uid) return pieces.remove(i);
        }
        return null;
    }

    /** Decrements durability of a keycard piece; removes it if depleted. Returns true if consumed. */
    public boolean consumeUse(int uid) {
        for (int i = 0; i < pieces.size(); i++) {
            Piece cur = pieces.get(i);
            if (cur.uid() != uid) continue;
            if (cur.usesLeft() <= 1) {
                pieces.remove(i);
            } else {
                pieces.set(i, cur.withUses(cur.usesLeft() - 1));
            }
            return true;
        }
        return false;
    }

    public boolean tidy() {
        List<Piece> solved = solve(cols, rows, pieces);
        if (solved == null) return false;
        pieces.clear();
        pieces.addAll(solved);
        return true;
    }

    /** Resizes grid (e.g. safe upgrade or bag swap) and returns any pieces that no longer fit. */
    public List<Piece> resize(int newCols, int newRows) {
        if (newCols < 1 || newRows < 1 || newCols * newRows > 54) {
            throw new IllegalArgumentException("Invalid resize: " + newCols + "x" + newRows);
        }
        this.cols = newCols;
        this.rows = newRows;
        List<Piece> solved = solve(newCols, newRows, pieces);
        if (solved != null) {
            pieces.clear();
            pieces.addAll(solved);
            return List.of();
        }
        List<Piece> kept = new ArrayList<>();
        List<Piece> overflow = new ArrayList<>();
        for (Piece p : pieces) {
            List<Piece> trial = new ArrayList<>(kept);
            trial.add(p);
            List<Piece> fit = solve(newCols, newRows, trial);
            if (fit != null) kept = fit;
            else overflow.add(p);
        }
        pieces.clear();
        pieces.addAll(kept);
        return overflow;
    }

    public int areaUsed() {
        int sum = 0;
        for (Piece p : pieces) sum += catalog.require(p.itemKey()).area();
        return sum;
    }

    public int totalValue() {
        int sum = 0;
        for (Piece p : pieces) {
            var def = catalog.require(p.itemKey());
            sum += def.hasFlag("apiToken") && p.provenance() != null && p.provenance().tokens() > 0
                ? seu.TokenCurve.price(p.provenance().tokens()) : def.price();
        }
        return sum;
    }

    private List<Piece> solve(int wLim, int hLim, List<Piece> src) {
        int total = 0;
        for (Piece p : src) total += catalog.require(p.itemKey()).area();
        int free = wLim * hLim - total;
        if (free < 0) return null;

        List<Piece> work = new ArrayList<>(src);
        work.sort(Comparator
            .comparingInt((Piece a) -> catalog.require(a.itemKey()).area())
            .thenComparingInt(a -> catalog.require(a.itemKey()).tier())
            .reversed());

        List<Piece> placed = new ArrayList<>(src.size());
        long full = wLim * hLim == 64 ? -1L : ((1L << (wLim * hLim)) - 1L);
        int[] budget = {40000};
        return backtrack(work, placed, 0L, free, wLim, hLim, full, budget) ? placed : null;
    }

    private boolean backtrack(
        List<Piece> rem, List<Piece> placed, long taken, int free,
        int wLim, int hLim, long full, int[] budget
    ) {
        if (--budget[0] < 0 || free < 0) return false;
        if (rem.isEmpty()) return true;
        long holes = full & ~taken;
        if (holes == 0) return false;

        if (catalog.require(rem.getFirst().itemKey()).area() == 1) {
            for (Piece v : rem) {
                int q = Long.numberOfTrailingZeros(holes);
                holes &= holes - 1;
                placed.add(v.withPos(q % wLim, q / wLim, 0));
            }
            return true;
        }

        int pos = Long.numberOfTrailingZeros(holes);
        int x = pos % wLim, y = pos / wLim;
        int seenAreas = 0;
        for (int i = 0; i < rem.size(); i++) {
            Piece p = rem.get(i);
            int area = catalog.require(p.itemKey()).area();
            if (area == 1 && free > 0) break;
            if ((seenAreas & (1 << area)) != 0) continue;
            seenAreas |= (1 << area);
            int tMax = turns(p.itemKey());
            for (int r = 0; r < tMax; r++) {
                int w = spanW(p.itemKey(), r);
                int h = spanH(p.itemKey(), r);
                if (x + w > wLim || y + h > hLim) continue;
                long mask = 0L;
                for (int dy = 0; dy < h; dy++) mask |= ((1L << w) - 1L) << (pos + wLim * dy);
                if ((taken & mask) != 0) continue;
                rem.remove(i);
                placed.add(p.withPos(x, y, r));
                if (backtrack(rem, placed, taken | mask, free, wLim, hLim, full, budget)) return true;
                placed.removeLast();
                rem.add(i, p);
                if (budget[0] <= 0) return false;
            }
        }
        return free > 0 && backtrack(rem, placed, taken | (1L << pos), free - 1, wLim, hLim, full, budget);
    }
}
