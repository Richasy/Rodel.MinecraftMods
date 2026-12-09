package dev.richasy.terravista.terrain.landscape;

import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

public final class DrainageBasin {
    @FunctionalInterface public interface ShoreBed { float height(int x,int z,float coarse); }
    private final SpillPool[] pools;
    private final LivingRegions livingRegions;
    private final GeologicalWonders wonders;
    public record Parameters(int rivers, float branchIncision, float mainIncision, float lakeChance,
                             double minimumLakeArea, double maximumLakeArea,
                             float lakeProgressMin, float lakeProgressMax, int seed) {
    }

    public static final class Sample {
        public static final int MAX_REACHES = 32;
        public float height;
        public float filledHeight;
        public float lakeLevel;
        public float isletFloor;
        public float riverDistance;
        public float waterDistance;
        public float riverLevel;
        public float accumulation;
        public float flowX;
        public float flowZ;
        public float discharge, grade, bend, signedDistance, riverX, riverZ, confinement, bankTilt;
        public int reachCount;
        public final float[] reachDistance = new float[MAX_REACHES];
        public final float[] reachWater = new float[MAX_REACHES];
        public final float[] reachDischarge = new float[MAX_REACHES];
        public final float[] reachGrade = new float[MAX_REACHES];
        public final float[] reachBend = new float[MAX_REACHES];
        public final float[] reachSignedDistance = new float[MAX_REACHES];
        public final float[] reachConfinement = new float[MAX_REACHES];
        public final float[] reachBankTilt = new float[MAX_REACHES];
        public final float[] reachX = new float[MAX_REACHES];
        public final float[] reachZ = new float[MAX_REACHES];
        public final float[] reachFlowX = new float[MAX_REACHES];
        public final float[] reachFlowZ = new float[MAX_REACHES];
        private float maxReachDistance;
        private float segDist, segWater, segFlow, segDischarge, segGrade, segBend;
        private float segFlowX, segFlowZ, segSignedDist, segX, segZ, segConf, segTilt;
        public float localRelief, terrainPosition;
        public float mountainWeight;
        public float rainShadow;
        public float basinTemperature;
        public float basinMoisture;
        private final int[] candidates = new int[160];
    }

    private record QueueNode(int index, float priority, int source) {
    }

    private static final Comparator<QueueNode> ORDER = Comparator.comparingDouble(QueueNode::priority)
            .thenComparingInt(QueueNode::index).thenComparingInt(QueueNode::source);
    private final int size;
    private final int spacing;
    private final int originX;
    private final int originZ;
    private final float seaLevel;
    private final float[] height;
    private final float[] filled;
    private final float[] water;
    private final boolean[] land;
    private final byte[] mountains;
    private final float[] rainShadow;
    private final float[] basinTemp;
    private final float[] basinMoist;
    private final int[] parent;
    private final int[] accumulation;
    private final float[] runoff;
    private final float[] discharge;
    private final float[] grade;
    private final float[] nodeConfinement;
    private final float[] nodeBankTilt;
    private final float[] nodeX;
    private final float[] nodeZ;
    private final boolean varied;
    private final int[] upstream;
    private final byte[] tributaries;
    private final int[] lake;
    private final int[] nearestWater;
    private final int channelThreshold;
    private final int mainThreshold;
    private final boolean riversEnabled;
    private int lakeCount;

    public DrainageBasin(int size, int spacing, int originX, int originZ, float seaLevel,
                         float[] height, boolean[] land, Parameters parameters) {
        this(size, spacing, originX, originZ, seaLevel, height, land, null, parameters);
    }

    public DrainageBasin(int size, int spacing, int originX, int originZ, float seaLevel,
                         float[] height, boolean[] land, float[] localRunoff, Parameters parameters) {
        this(size,spacing,originX,originZ,seaLevel,height,land,localRunoff,parameters,null);
    }

    public DrainageBasin(int size,int spacing,int originX,int originZ,float seaLevel,
                         float[] height,boolean[] land,float[] localRunoff,Parameters parameters,ShoreBed shore) {
        this(size, spacing, originX, originZ, seaLevel, height, land, localRunoff, parameters, shore, null);
    }

    public DrainageBasin(int size,int spacing,int originX,int originZ,float seaLevel,
                         float[] height,boolean[] land,float[] localRunoff,Parameters parameters,ShoreBed shore,byte[] mountains) {
        this(size,spacing,originX,originZ,seaLevel,height,land,localRunoff,parameters,shore,mountains,null);
    }

    public DrainageBasin(int size,int spacing,int originX,int originZ,float seaLevel,
                         float[] height,boolean[] land,float[] localRunoff,Parameters parameters,ShoreBed shore,
                         byte[] mountains,boolean[] regionalVolcanoes) {
        this(size,spacing,originX,originZ,seaLevel,height,land,localRunoff,parameters,shore,mountains,regionalVolcanoes,
                regionalVolcanoes!=null,null,null,null);
    }

    public DrainageBasin(int size,int spacing,int originX,int originZ,float seaLevel,
                         float[] height,boolean[] land,float[] localRunoff,Parameters parameters,ShoreBed shore,
                         byte[] mountains,boolean[] regionalVolcanoes,boolean buildLivingRegions,
                         float[] carbonate,float[] temperature,float[] moisture) {
        if (size < 3 || spacing < 1 || height.length != size * size || land.length != height.length) {
            throw new IllegalArgumentException("Invalid drainage grid");
        }
        this.size = size;
        this.spacing = spacing;
        this.originX = originX;
        this.originZ = originZ;
        this.seaLevel = seaLevel;
        this.height = height.clone();
        this.land = land.clone();
        this.mountains = mountains == null ? null : mountains.clone();
        this.basinTemp = temperature == null ? null : temperature.clone();
        this.basinMoist = moisture == null ? null : moisture.clone();
        int count = height.length;
        filled = new float[count];
        water = new float[count];
        parent = new int[count];
        accumulation = new int[count];
        if (localRunoff != null && localRunoff.length != count) throw new IllegalArgumentException("Invalid runoff grid");
        varied = localRunoff != null;
        runoff = new float[count];
        discharge = new float[count];
        grade = new float[count];
        nodeConfinement = varied ? new float[count] : null;
        nodeBankTilt = varied ? new float[count] : null;
        nodeX = varied ? new float[count] : null;
        nodeZ = varied ? new float[count] : null;
        upstream = new int[count];
        tributaries = new byte[count];
        lake = new int[count];
        nearestWater = new int[count];
        Arrays.fill(parent, -1);
        Arrays.fill(lake, -1);
        Arrays.fill(nearestWater, -1);
        int landCount = 0;
        for (int i = 0; i < count; i++) {
            if (!Float.isFinite(height[i])) throw new IllegalArgumentException("Non-finite terrain height");
            float rain = localRunoff == null ? 1 : localRunoff[i];
            if (!Float.isFinite(rain) || rain < 0) throw new IllegalArgumentException("Invalid local runoff");
            runoff[i] = discharge[i] = land[i] ? rain : 0;
            if (land[i]) landCount++;
        }
        channelThreshold = Math.max(4, landCount / Math.max(1, parameters.rivers() * 24));
        mainThreshold = Math.max(channelThreshold + 1, landCount / Math.max(1, parameters.rivers()));
        riversEnabled = parameters.rivers() > 0;
        int[] order = flood();
        for (int i = 0; i < count; i++) accumulation[i] = land[i] ? 1 : 0;
        float[] toOutlet = new float[count];
        float[] fromHead = new float[count];
        for (int node : order) {
            if (parent[node] >= 0) toOutlet[node] = toOutlet[parent[node]] + edgeLength(node, parent[node]);
        }
        for (int i = count - 1; i >= 0; i--) {
            int node = order[i];
            int downstream = parent[node];
            if (downstream >= 0) {
                accumulation[downstream] += accumulation[node];
                discharge[downstream] += discharge[node];
                fromHead[downstream] = Math.max(fromHead[downstream], fromHead[node] + edgeLength(node, downstream));
            }
        }
        for (int node = 0; node < count; node++) {
            if (channel(node) && parent[node] >= 0) {
                upstream[parent[node]] = node;
                tributaries[parent[node]]++;
            }
        }
        selectLakes(parameters, toOutlet, fromHead);
        java.util.Map<Integer,SpillPool> byId = new java.util.LinkedHashMap<>();
        if (shore != null) {
            var bounds = new java.util.LinkedHashMap<Integer,int[]>();
            for(int i=0;i<count;i++) if(lake[i]>=0) {
                int[] b=bounds.computeIfAbsent(lake[i],id->new int[]{size,size,0,0,id});
                b[0]=Math.min(b[0],i%size); b[1]=Math.min(b[1],i/size);
                b[2]=Math.max(b[2],i%size); b[3]=Math.max(b[3],i/size);
                if(height[i]<height[b[4]]) b[4]=i;
            }
            bounds.forEach((id,b)->byId.put(id,new SpillPool(originX+(b[0]-2)*spacing,originZ+(b[1]-2)*spacing,
                    originX+(b[2]+2)*spacing,originZ+(b[3]+2)*spacing,Math.max(2,spacing/6),
                    originX+b[4]%size*spacing,originZ+b[4]/size*spacing,filled[id],seaLevel,
                    (wx,wz)->shore.height(wx,wz,heightAt((wx-originX)/(float)spacing,(wz-originZ)/(float)spacing)),
                    regionalVolcanoes!=null,parameters.seed())));
            for(int i=0;i<count;i++) if(lake[i]>=0 && !byId.get(lake[i]).contains(originX+i%size*spacing,originZ+i/size*spacing)) lake[i]=-1;
        }
        pools=shore==null ? null : byId.values().toArray(SpillPool[]::new);
        for (int i = 0; i < count; i++) {
            float mainness = Math.clamp((accumulation[i] - channelThreshold)
                    / (float) (mainThreshold - channelThreshold), 0, 1);
            float incision = lerp(parameters.branchIncision(), parameters.mainIncision(), mainness);
            water[i] = !land[i] ? seaLevel : lake[i] >= 0 ? pools==null ? filled[i] : byId.get(lake[i]).head : Math.max(seaLevel, height[i] - incision);
        }
        // Breach unselected sinks along their lowest spill route; selected pools retain their spill head.
        for (int i = count - 1; i >= 0; i--) {
            int node = order[i], downstream = parent[node];
            if (downstream >= 0 && lake[downstream] < 0) {
                water[downstream] = Math.min(water[downstream], water[node]);
            }
        }
        for (int node : order) {
            if (parent[node] >= 0) water[node] = Math.max(water[node], water[parent[node]]);
        }
        for (int node = 0; node < count; node++) {
            if (parent[node] >= 0) grade[node] = Math.max(0, water[node] - water[parent[node]]) / edgeLength(node, parent[node]);
        }
        if (varied) computeSmoothConfinement();
        if (varied) computeMeanderedNodes(parameters.seed(), order, toOutlet, fromHead);
        findNearestWater();
        rainShadow = computeRainShadow(parameters.seed());
        livingRegions=!buildLivingRegions || regionalVolcanoes==null ? null : new LivingRegions(size,spacing,originX,originZ,seaLevel,
                parameters.seed(),this.height,this.land,lake,nearestWater,regionalVolcanoes);
        wonders=carbonate==null ? null : new GeologicalWonders(size,spacing,originX,originZ,seaLevel,
                parameters.seed(),this.height,this.land,lake,nearestWater,this.mountains,regionalVolcanoes,
                carbonate,temperature,moisture,livingRegions);
    }

    public java.util.List<LivingRegions.Site> livingRegions() {
        return livingRegions==null ? java.util.List.of() : livingRegions.all();
    }

    public LivingRegions.Site livingRegionAt(float x,float z) { return livingRegions==null ? null : livingRegions.at(x,z); }

    public java.util.List<GeologicalWonders.Site> wonders() {
        return wonders==null ? java.util.List.of() : wonders.all();
    }

    public GeologicalWonders.Site wonderAt(float x,float z) { return wonders==null ? null : wonders.at(x,z); }

    private int[] flood() {
        var queue = new PriorityQueue<>(ORDER);
        boolean[] visited = new boolean[height.length];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                if (!land[i] || x == 0 || z == 0 || x == size - 1 || z == size - 1) {
                    visited[i] = true;
                    filled[i] = land[i] ? height[i] : seaLevel;
                    queue.add(new QueueNode(i, filled[i], i));
                }
            }
        }
        int[] order = new int[height.length];
        int next = 0;
        while (!queue.isEmpty()) {
            int node = queue.remove().index();
            order[next++] = node;
            int x = node % size, z = node / size;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, nz = z + dz;
                    if ((dx == 0 && dz == 0) || nx < 0 || nz < 0 || nx >= size || nz >= size) continue;
                    int neighbor = nz * size + nx;
                    if (visited[neighbor]) continue;
                    visited[neighbor] = true;
                    parent[neighbor] = node;
                    filled[neighbor] = Math.max(height[neighbor], filled[node]);
                    queue.add(new QueueNode(neighbor, filled[neighbor], neighbor));
                }
            }
        }
        return order;
    }

    private void selectLakes(Parameters parameters, float[] toOutlet, float[] fromHead) {
        boolean[] visited = new boolean[height.length];
        int[] group = new int[height.length];
        for (int start = 0; start < height.length; start++) {
            if (visited[start] || !land[start] || filled[start] <= seaLevel + 1 || filled[start] - height[start] < 2) continue;
            int count = 1, wet = 0, deepest = start;
            group[0] = start;
            visited[start] = true;
            for (int head = 0; head < count; head++) {
                int node = group[head];
                if (filled[node] - height[node] > 0.25f) wet++;
                if (height[node] < height[deepest]) deepest = node;
                int x = node % size, z = node / size;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, nz = z + dz;
                        if ((dx == 0 && dz == 0) || nx < 0 || nz < 0 || nx >= size || nz >= size) continue;
                        int neighbor = nz * size + nx;
                        if (visited[neighbor] || !land[neighbor]
                                || Math.abs(filled[neighbor] - filled[start]) > 0.0001f) continue;
                        visited[neighbor] = true;
                        group[count++] = neighbor;
                    }
                }
            }
            double area = wet * (double) spacing * spacing;
            float progress = fromHead[deepest] / Math.max(1, toOutlet[deepest] + fromHead[deepest]);
            if (area < parameters.minimumLakeArea() || area > parameters.maximumLakeArea()
                    || progress < parameters.lakeProgressMin() || progress > parameters.lakeProgressMax()
                    || random(parameters.seed(), start) >= parameters.lakeChance()) continue;
            for (int i = 0; i < count; i++) lake[group[i]] = start;
            lakeCount++;
        }
    }

    private void findNearestWater() {
        var queue = new PriorityQueue<>(ORDER);
        float[] distance = new float[height.length];
        Arrays.fill(distance, Float.POSITIVE_INFINITY);
        for (int i = 0; i < height.length; i++) {
            if (channel(i) || lake[i] >= 0 && filled[i] > height[i] + 0.25f) {
                nearestWater[i] = i;
                distance[i] = 0;
                queue.add(new QueueNode(i, 0, i));
            }
        }
        while (!queue.isEmpty()) {
            QueueNode entry = queue.remove();
            if (entry.source() != nearestWater[entry.index()] || entry.priority() != distance[entry.index()]) continue;
            int x = entry.index() % size, z = entry.index() / size;
            int sx = entry.source() % size, sz = entry.source() / size;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int nx = x + dx, nz = z + dz;
                    if ((dx == 0 && dz == 0) || nx < 0 || nz < 0 || nx >= size || nz >= size) continue;
                    int neighbor = nz * size + nx;
                    float d = (nx - sx) * (float) (nx - sx) + (nz - sz) * (float) (nz - sz);
                    if (d < distance[neighbor] || d == distance[neighbor] && entry.source() < nearestWater[neighbor]) {
                        distance[neighbor] = d;
                        nearestWater[neighbor] = entry.source();
                        queue.add(new QueueNode(neighbor, d, entry.source()));
                    }
                }
            }
        }
    }

    public void sample(float worldX, float worldZ, Sample result) {
        float gx = Math.clamp((worldX - originX) / spacing, 0, size - 1);
        float gz = Math.clamp((worldZ - originZ) / spacing, 0, size - 1);
        int x = Math.min(size - 2, (int) gx), z = Math.min(size - 2, (int) gz);
        float fx = gx - x, fz = gz - z;
        int a = z * size + x, b = a + 1, c = a + size, d = c + 1;
        result.height = bilerp(height[a], height[b], height[c], height[d], fx, fz);
        result.mountainWeight = mountains == null ? 0 : bilerp(mountains[a], mountains[b], mountains[c], mountains[d],
                fx*fx*(3-2*fx), fz*fz*(3-2*fz));
        result.rainShadow = bilerp(rainShadow[a], rainShadow[b], rainShadow[c], rainShadow[d], fx, fz);
        result.basinTemperature = basinTemp == null ? 0f : bilerp(basinTemp[a], basinTemp[b], basinTemp[c], basinTemp[d], fx, fz);
        result.basinMoisture = basinMoist == null ? 0f : bilerp(basinMoist[a], basinMoist[b], basinMoist[c], basinMoist[d], fx, fz);
        result.filledHeight = bilerp(filled[a], filled[b], filled[c], filled[d], fx, fz);
        result.lakeLevel = Float.NaN;
        result.isletFloor = Float.NaN;
        result.riverDistance = Float.POSITIVE_INFINITY;
        result.waterDistance = Float.POSITIVE_INFINITY;
        result.riverLevel = seaLevel;
        result.accumulation = 0;
        result.flowX = result.flowZ = 0;
        result.discharge = result.grade = result.bend = result.signedDistance = 0;
        result.riverX = worldX;
        result.riverZ = worldZ;
        result.confinement = result.bankTilt = 0;
        result.reachCount = 0;
        result.maxReachDistance = Float.POSITIVE_INFINITY;
        int candidates = 0;
        for (int corner = 0; corner < 4; corner++) {
            int i = a + (corner & 1) + (corner >>> 1) * size;
            if (channel(i)) candidates = addCandidate(result.candidates, candidates, i);
            if (lake[i] >= 0 && result.filledHeight - result.height > 0.15f
                    && result.height < filled[i] - 0.15f) {
                if (!Float.isFinite(result.lakeLevel) || filled[i] < result.lakeLevel) result.lakeLevel = filled[i];
            }
            if (nearestWater[i] >= 0) {
                int nearest = nearestWater[i];
                double dx = gx - nearest % size, dz = gz - nearest / size;
                result.waterDistance = Math.min(result.waterDistance, (float) Math.hypot(dx, dz) * spacing);
                if (channel(nearest)) {
                    candidates = addCandidate(result.candidates, candidates, nearest);
                    int p = parent[nearest];
                    if (p >= 0 && channel(p)) candidates = addCandidate(result.candidates, candidates, p);
                    int nx = nearest % size, nz = nearest / size;
                    for (int dzN = -1; dzN <= 1; dzN++) {
                        for (int dxN = -1; dxN <= 1; dxN++) {
                            int cx = nx + dxN, cz = nz + dzN;
                            if ((dxN == 0 && dzN == 0) || cx < 0 || cz < 0 || cx >= size || cz >= size) continue;
                            int child = cz * size + cx;
                            if (parent[child] == nearest && channel(child)) {
                                candidates = addCandidate(result.candidates, candidates, child);
                            }
                        }
                    }
                }
            }
        }
        // Scan all channel nodes across a wide ring so meandered channels and carving valley reaches never pop
        // across grid-cell boundaries (wider grid radius on fine island grids where spacing is 8..12 blocks).
        int ring = spacing <= 24 ? Math.max(5, Math.min(7, (56 + spacing - 1) / spacing)) : 4;
        int minGx = Math.max(0, x - ring), maxGx = Math.min(size - 1, x + ring + 1);
        int minGz = Math.max(0, z - ring), maxGz = Math.min(size - 1, z + ring + 1);
        for (int gzRing = minGz; gzRing <= maxGz; gzRing++) {
            int row = gzRing * size;
            for (int gxRing = minGx; gxRing <= maxGx; gxRing++) {
                int cellIdx = row + gxRing;
                if (channel(cellIdx)) candidates = addCandidate(result.candidates, candidates, cellIdx);
            }
        }
        for (int i = 0; i < candidates; i++) {
            segment(result.candidates[i], gx, gz, result);
        }
        result.waterDistance = Math.min(result.waterDistance, result.riverDistance);
        if(pools!=null) {
            result.lakeLevel=Float.NaN;
            for(var pool:pools) if(pool.contains(worldX,worldZ) && (!Float.isFinite(result.lakeLevel)||pool.head<result.lakeLevel)) {
                result.lakeLevel=pool.head;
                result.isletFloor=pool.isletFloor(worldX,worldZ);
            }
        }
        if (Float.isFinite(result.lakeLevel)) result.waterDistance = 0;
    }

    private static int addCandidate(int[] arr, int count, int value) {
        for (int i = 0; i < count; i++) {
            if (arr[i] == value) return count;
        }
        if (count < arr.length) arr[count++] = value;
        return count;
    }

    /** Precomputes valley confinement and bank tilt per channel node and smooths them along the river network. */
    private void computeSmoothConfinement() {
        int count = height.length;
        float[] rawConf = new float[count];
        float[] rawTilt = new float[count];
        for (int node = 0; node < count; node++) {
            if (!channel(node)) continue;
            int downstream = parent[node];
            if (downstream < 0) continue;
            float fx = (downstream % size) - (node % size);
            float fz = (downstream / size) - (node / size);
            float len = (float) Math.hypot(fx, fz);
            if (len < 1e-4f) continue;
            fx /= len;
            fz /= len;
            float rx = node % size, rz = node / size;
            float nx = -fz * 0.85f, nz = fx * 0.85f;
            float center = height[node];
            float left = heightAt(rx + nx, rz + nz);
            float right = heightAt(rx - nx, rz - nz);
            rawConf[node] = Math.clamp(((left + right) * 0.5f - center) / (spacing * 0.5f), 0, 1);
            rawTilt[node] = Math.clamp((left - right) / spacing, -1, 1);
        }
        // Two passes of along-channel smoothing eliminate abrupt bend confinement jumps.
        float[] cSrc = rawConf, cDst = nodeConfinement;
        float[] tSrc = rawTilt, tDst = nodeBankTilt;
        for (int pass = 0; pass < 2; pass++) {
            for (int node = 0; node < count; node++) {
                if (!channel(node)) { cDst[node] = 0; tDst[node] = 0; continue; }
                float wSum = 2f;
                float cAcc = cSrc[node] * 2f;
                float tAcc = tSrc[node] * 2f;
                int p = parent[node];
                if (p >= 0 && channel(p)) { cAcc += cSrc[p]; tAcc += tSrc[p]; wSum += 1f; }
                if (tributaries[node] == 1) {
                    int u = upstream[node];
                    if (u >= 0 && channel(u)) { cAcc += cSrc[u]; tAcc += tSrc[u]; wSum += 1f; }
                }
                cDst[node] = cAcc / wSum;
                tDst[node] = tAcc / wSum;
            }
            if (pass == 0) {
                System.arraycopy(cDst, 0, cSrc, 0, count);
                System.arraycopy(tDst, 0, tSrc, 0, count);
            }
        }
    }

    /**
     * Relaxes rigid D8 45/90-degree channel corners and overlays natural multi-harmonic alluvial meandering
     * onto interior channel control points while keeping lake lips, sea outlets, and multi-branch junctions
     * topologically watertight.
     */
    private void computeMeanderedNodes(int seed, int[] order, float[] toOutlet, float[] fromHead) {
        int count = height.length;
        for (int i = 0; i < count; i++) {
            nodeX[i] = i % size;
            nodeZ[i] = i / size;
        }
        if (!riversEnabled) return;

        int[] outletId = new int[count];
        for (int node : order) {
            outletId[node] = parent[node] >= 0 ? outletId[parent[node]] : node;
        }

        boolean[] touchesLake = new boolean[count];
        for (int i = 0; i < count; i++) {
            if (!channel(i)) continue;
            if (lake[i] >= 0) touchesLake[i] = true;
            int p = parent[i];
            if (p >= 0 && lake[p] >= 0) touchesLake[i] = true;
            if (p >= 0 && lake[i] >= 0) touchesLake[p] = true;
        }

        float[] mobility = new float[count];
        for (int i = 0; i < count; i++) {
            if (!channel(i) || !land[i] || parent[i] < 0 || touchesLake[i]) continue;
            if (!land[parent[i]]) continue; // Keep ocean outlet node anchored on the coastline.
            // Keep multi-tributary junctions and their immediate incoming edges pinned so Y-confluences stay crisp
            // and never cross or shift upstream discharge midpoints.
            if (tributaries[i] > 1 || (parent[i] >= 0 && tributaries[parent[i]] > 1)) continue;
            if (tributaries[i] == 0) mobility[i] = 0.22f;
            else mobility[i] = 1.0f;
        }

        boolean brookScale = spacing <= 24;
        float[] tmpX = new float[count];
        float[] tmpZ = new float[count];

        // Pass 1: Laplacian curve relaxation removes rigid D8 stair-step kinks.
        int relaxPasses = brookScale ? 3 : 1;
        float relaxStrength = brookScale ? 0.50f : 0.35f;
        for (int pass = 0; pass < relaxPasses; pass++) {
            System.arraycopy(nodeX, 0, tmpX, 0, count);
            System.arraycopy(nodeZ, 0, tmpZ, 0, count);
            for (int i = 0; i < count; i++) {
                if (mobility[i] <= 0f || tributaries[i] != 1) continue;
                int u = upstream[i];
                int d = parent[i];
                if (u < 0 || d < 0) continue;
                float w = relaxStrength * mobility[i];
                tmpX[i] = lerp(nodeX[i], 0.5f * (nodeX[u] + nodeX[d]), w);
                tmpZ[i] = lerp(nodeZ[i], 0.5f * (nodeZ[u] + nodeZ[d]), w);
            }
            System.arraycopy(tmpX, 0, nodeX, 0, count);
            System.arraycopy(tmpZ, 0, nodeZ, 0, count);
        }

        // Compute smoothed along-channel unit tangents and existing bend curvature from relaxed geometry.
        float[] tx = new float[count];
        float[] tz = new float[count];
        float[] localBend = new float[count];
        for (int i = 0; i < count; i++) {
            if (!channel(i) || parent[i] < 0) continue;
            int d = parent[i];
            float dx, dz;
            if (tributaries[i] == 1 && upstream[i] >= 0) {
                int u = upstream[i];
                float ix = nodeX[i] - nodeX[u], iz = nodeZ[i] - nodeZ[u];
                float ox = nodeX[d] - nodeX[i], oz = nodeZ[d] - nodeZ[i];
                float li = (float) Math.hypot(ix, iz);
                float lo = (float) Math.hypot(ox, oz);
                if (li > 1e-4f && lo > 1e-4f) {
                    localBend[i] = Math.abs((ix * oz - iz * ox) / (li * lo));
                }
                dx = nodeX[d] - nodeX[u];
                dz = nodeZ[d] - nodeZ[u];
            } else {
                dx = nodeX[d] - nodeX[i];
                dz = nodeZ[d] - nodeZ[i];
            }
            float len = (float) Math.hypot(dx, dz);
            if (len > 1e-4f) {
                tx[i] = dx / len;
                tz[i] = dz / len;
            }
        }
        // One pass of tangent smoothing keeps the lateral normal rotating smoothly around bends.
        float[] stx = new float[count];
        float[] stz = new float[count];
        for (int i = 0; i < count; i++) {
            if (!channel(i)) continue;
            float ax = tx[i] * 2f, az = tz[i] * 2f;
            int d = parent[i];
            if (d >= 0 && channel(d)) { ax += tx[d]; az += tz[d]; }
            if (tributaries[i] == 1 && upstream[i] >= 0 && channel(upstream[i])) {
                ax += tx[upstream[i]];
                az += tz[upstream[i]];
            }
            float len = (float) Math.hypot(ax, az);
            if (len > 1e-4f) {
                stx[i] = ax / len;
                stz[i] = az / len;
            } else {
                stx[i] = tx[i];
                stz[i] = tz[i];
            }
        }

        // Pass 2: Multi-harmonic alluvial meandering perpendicular to the local tangent, guarded by terrain.
        // Keep wavelengths comfortably above grid spacing so bends sweep gracefully without hairpin kinks.
        float l1 = spacing * (brookScale ? 8.5f : 6.4f);
        float l2 = spacing * (brookScale ? 5.1f : 3.7f);
        float baseAmp = brookScale ? 0.72f : 0.36f;
        float maxShift = brookScale ? 1.05f : 0.75f;
        float maxClimb = brookScale ? 6.0f : 12.0f;
        System.arraycopy(nodeX, 0, tmpX, 0, count);
        System.arraycopy(nodeZ, 0, tmpZ, 0, count);
        for (int i = 0; i < count; i++) {
            if (mobility[i] <= 0f) continue;
            float txi = stx[i], tzi = stz[i];
            if (txi == 0f && tzi == 0f) continue;
            float gx0 = i % size, gz0 = i / size;
            float wx = originX + nodeX[i] * spacing;
            float wz = originZ + nodeZ[i] * spacing;
            float phaseNoise = smoothNoise2D(wx / (spacing * 7.5f), wz / (spacing * 7.5f), seed ^ 0x4C1A9);
            float ampNoise = 0.65f + 0.45f * (0.5f + 0.5f * smoothNoise2D(wx / (spacing * 11f), wz / (spacing * 11f), seed ^ 0x71E2B));
            float s = toOutlet[i];
            float streamPhase = random(seed ^ 0x3A5F9, outletId[i]) * 6.2831853f;
            float t1 = s * (6.2831853f / l1) + phaseNoise * 3.2f + streamPhase;
            float t2 = s * (6.2831853f / l2) - phaseNoise * 2.1f + streamPhase * 1.63f + 1.15f;
            float wave = 0.72f * (float) Math.sin(t1) + 0.36f * (float) Math.sin(t2);
            float conf = nodeConfinement != null ? nodeConfinement[i] : 0f;
            float mouthTaper = Math.min(1f, s / (spacing * 2.2f));
            float headTaper = Math.min(1f, fromHead[i] / (spacing * 1.6f));
            float bendDamp = 1f - 0.55f * Math.clamp(localBend[i], 0f, 1f);
            float offset = wave * baseAmp * ampNoise * mobility[i] * mouthTaper
                    * (0.35f + 0.65f * headTaper) * (1f - 0.55f * conf) * bendDamp;
            float candX = Math.clamp(nodeX[i] - tzi * offset, 1f, size - 2f);
            float candZ = Math.clamp(nodeZ[i] + txi * offset, 1f, size - 2f);
            float sdx = candX - gx0, sdz = candZ - gz0;
            float shift = (float) Math.hypot(sdx, sdz);
            if (shift > maxShift) {
                float clampScale = maxShift / shift;
                candX = gx0 + sdx * clampScale;
                candZ = gz0 + sdz * clampScale;
            }
            // Keep land channels cleanly above sea level and hugging the valley floor rather than slicing ridges.
            float hNew = heightAt(candX, candZ);
            for (int step = 0; step < 4 && hNew <= seaLevel + 0.7f; step++) {
                candX = lerp(gx0, candX, 0.5f);
                candZ = lerp(gz0, candZ, 0.5f);
                hNew = heightAt(candX, candZ);
            }
            if (hNew <= seaLevel + 0.7f) {
                candX = gx0;
                candZ = gz0;
            } else if (hNew > height[i] + maxClimb) {
                float damp = Math.clamp(maxClimb / (hNew - height[i]), 0.15f, 1f);
                candX = lerp(gx0, candX, damp);
                candZ = lerp(gz0, candZ, damp);
            }
            tmpX[i] = candX;
            tmpZ[i] = candZ;
        }
        System.arraycopy(tmpX, 0, nodeX, 0, count);
        System.arraycopy(tmpZ, 0, nodeZ, 0, count);

        // Pass 3: Two gentle post-guard smoothing passes guarantee smooth curvature with zero tight hairpins.
        int smoothPasses = brookScale ? 2 : 1;
        for (int pass = 0; pass < smoothPasses; pass++) {
            System.arraycopy(nodeX, 0, tmpX, 0, count);
            System.arraycopy(nodeZ, 0, tmpZ, 0, count);
            for (int i = 0; i < count; i++) {
                if (mobility[i] <= 0f || tributaries[i] != 1) continue;
                int u = upstream[i];
                int d = parent[i];
                if (u < 0 || d < 0) continue;
                float sx = 0.56f * nodeX[i] + 0.22f * nodeX[u] + 0.22f * nodeX[d];
                float sz = 0.56f * nodeZ[i] + 0.22f * nodeZ[u] + 0.22f * nodeZ[d];
                if (heightAt(sx, sz) > seaLevel + 0.5f) {
                    tmpX[i] = sx;
                    tmpZ[i] = sz;
                }
            }
            System.arraycopy(tmpX, 0, nodeX, 0, count);
            System.arraycopy(tmpZ, 0, nodeZ, 0, count);
        }
    }

    /**
     * Returns a smooth [0..1] fade factor that drops to 0 near any lake cell so external domain warping
     * never pulls a lake shoreline off its topographic bowl.
     */
    public float lakeWarpDamping(float worldX, float worldZ) {
        float gx = (worldX - originX) / spacing, gz = (worldZ - originZ) / spacing;
        int cx = Math.clamp((int) Math.floor(gx), 0, size - 1);
        int cz = Math.clamp((int) Math.floor(gz), 0, size - 1);
        float minDist2 = Float.POSITIVE_INFINITY;
        int minGx = Math.max(0, cx - 3), maxGx = Math.min(size - 1, cx + 4);
        int minGz = Math.max(0, cz - 3), maxGz = Math.min(size - 1, cz + 4);
        for (int gz0 = minGz; gz0 <= maxGz; gz0++) {
            int row = gz0 * size;
            for (int gx0 = minGx; gx0 <= maxGx; gx0++) {
                if (lake[row + gx0] >= 0) {
                    float dx = gx - gx0, dz = gz - gz0;
                    float d2 = dx * dx + dz * dz;
                    if (d2 < minDist2) minDist2 = d2;
                }
            }
        }
        if (!Float.isFinite(minDist2)) return 1f;
        float dist = (float) Math.sqrt(minDist2);
        float t = Math.clamp((dist - 1.2f) / 2.2f, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private float coordX(int node) {
        return nodeX != null ? nodeX[node] : (node % size);
    }

    private float coordZ(int node) {
        return nodeZ != null ? nodeZ[node] : (node / size);
    }

    private static float smoothNoise2D(float x, float z, int seed) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        float fx = x - ix, fz = z - iz;
        fx = fx * fx * (3f - 2f * fx);
        fz = fz * fz * (3f - 2f * fz);
        float a = signedHash2D(ix, iz, seed);
        float b = signedHash2D(ix + 1, iz, seed);
        float c = signedHash2D(ix, iz + 1, seed);
        float d = signedHash2D(ix + 1, iz + 1, seed);
        return bilerp(a, b, c, d, fx, fz);
    }

    private static float signedHash2D(int x, int z, int seed) {
        int v = seed ^ x * 0x7feb352d ^ z * 0x846ca68b;
        v = (v ^ (v >>> 16)) * 0x7feb352d;
        v = (v ^ (v >>> 15)) * 0x846ca68b;
        return ((v ^ (v >>> 16)) >>> 8) / 8388608f - 1f;
    }

    public void sampleLandform(float worldX, float worldZ, Sample result) {
        float gx = (worldX - originX) / spacing, gz = (worldZ - originZ) / spacing;
        float radius = 192f / spacing;
        float center = heightAt(gx, gz), low = center, high = center, sum = 0;
        for (int z = -1; z <= 1; z++) {
            for (int x = -1; x <= 1; x++) {
                if (x == 0 && z == 0) continue;
                float neighbor = heightAt(gx + x * radius, gz + z * radius);
                low = Math.min(low, neighbor);
                high = Math.max(high, neighbor);
                sum += neighbor;
            }
        }
        result.localRelief = high - low;
        result.terrainPosition = Math.clamp((center - sum / 8) / Math.max(6, (high - low) * 0.5f), -1, 1);
    }

    public float groundSlope(float worldX, float worldZ) {
        float gx = (worldX - originX) / spacing, gz = (worldZ - originZ) / spacing;
        float r = 32f / spacing;
        return (float) Math.hypot(heightAt(gx + r, gz) - heightAt(gx - r, gz),
                heightAt(gx, gz + r) - heightAt(gx, gz - r)) / 64;
    }

    public float groundHeight(float worldX, float worldZ) {
        return heightAt((worldX-originX)/spacing, (worldZ-originZ)/spacing);
    }

    public float lakeClearance(float worldX, float worldZ, float limit) {
        if (pools != null) {
            // Preserve even a *dry* saddle that determined the spill head, not just the wet cells.
            for (var pool : pools) limit = Math.min(limit, pool.distanceToSurvey(worldX, worldZ));
        }
        return limit;
    }

    private void segment(int node, float x, float z, Sample result) {
        int downstream = parent[node];
        if (!channel(node) || downstream < 0) return;
        float nx = coordX(node), nz = coordZ(node);
        float px = coordX(downstream), pz = coordZ(downstream);
        boolean hasUpstream = tributaries[node] == 1;
        int child = upstream[node];
        float ux = hasUpstream ? coordX(child) : nx;
        float uz = hasUpstream ? coordZ(child) : nz;
        float ax = hasUpstream ? (nx + ux) * 0.5f : nx;
        float az = hasUpstream ? (nz + uz) * 0.5f : nz;
        float startWater = hasUpstream ? (water[child] + water[node]) * 0.5f : water[node];
        float startFlow = hasUpstream ? (accumulation[child] + accumulation[node]) * 0.5f : accumulation[node];
        boolean continues = channel(downstream);
        float cx = continues ? (nx + px) * 0.5f : px;
        float cz = continues ? (nz + pz) * 0.5f : pz;
        float endWater = continues ? (water[node] + water[downstream]) * 0.5f : water[downstream];
        float endFlow = continues ? (accumulation[node] + accumulation[downstream]) * 0.5f : accumulation[downstream];
        float startDischarge = hasUpstream ? (discharge[child] + discharge[node]) * 0.5f : discharge[node];
        // Other tributaries join at the junction, not halfway up this incoming branch.
        float endDischarge = continues && tributaries[downstream] == 1
                ? (discharge[node] + discharge[downstream]) * 0.5f : discharge[node];
        float startGrade = hasUpstream ? (grade[child] + grade[node]) * 0.5f : grade[node];
        float endGrade = continues ? (grade[node] + grade[downstream]) * 0.5f : grade[node];
        float startConf = varied ? (hasUpstream ? (nodeConfinement[child] + nodeConfinement[node]) * 0.5f : nodeConfinement[node]) : 0f;
        float endConf = varied ? (continues ? (nodeConfinement[node] + nodeConfinement[downstream]) * 0.5f : nodeConfinement[node]) : 0f;
        float startTilt = varied ? (hasUpstream ? (nodeBankTilt[child] + nodeBankTilt[node]) * 0.5f : nodeBankTilt[node]) : 0f;
        float endTilt = varied ? (continues ? (nodeBankTilt[node] + nodeBankTilt[downstream]) * 0.5f : nodeBankTilt[node]) : 0f;
        float turn = 0;
        if (hasUpstream) {
            float ix = nx - ux, iz = nz - uz, ox = px - nx, oz = pz - nz;
            float denom = (float) Math.sqrt((ix * ix + iz * iz) * (ox * ox + oz * oz));
            if (denom > 1e-4f) {
                float sinTurn = (ix * oz - iz * ox) / denom;
                turn = varied ? Math.clamp(sinTurn * 1.15f, -0.70f, 0.70f) : sinTurn;
            }
        }
        result.segDist = Float.POSITIVE_INFINITY;
        if (hasUpstream) {
            float previousX = ax, previousZ = az;
            int steps = 8;
            for (int step = 1; step <= steps; step++) {
                float t0 = (step - 1) / (float) steps;
                float t = step / (float) steps, s = 1 - t;
                float nextX = s * s * ax + 2 * s * t * nx + t * t * cx;
                float nextZ = s * s * az + 2 * s * t * nz + t * t * cz;
                line(previousX, previousZ, nextX, nextZ,
                        lerp(startWater, endWater, t0), lerp(startWater, endWater, t),
                        lerp(startFlow, endFlow, t0), lerp(startFlow, endFlow, t),
                        lerp(startDischarge, endDischarge, t0), lerp(startDischarge, endDischarge, t),
                        lerp(startGrade, endGrade, t0), lerp(startGrade, endGrade, t),
                        turn * 4 * t0 * (1 - t0), turn * 4 * t * (1 - t),
                        lerp(startConf, endConf, t0), lerp(startConf, endConf, t),
                        lerp(startTilt, endTilt, t0), lerp(startTilt, endTilt, t),
                        x, z, result);
                previousX = nextX;
                previousZ = nextZ;
            }
        } else {
            line(ax, az, cx, cz, startWater, endWater, startFlow, endFlow,
                    startDischarge, endDischarge, startGrade, endGrade, 0, 0,
                    startConf, endConf, startTilt, endTilt, x, z, result);
        }
        if (continues && tributaries[downstream] != 1) {
            float dConf = varied ? nodeConfinement[downstream] : 0f;
            float dTilt = varied ? nodeBankTilt[downstream] : 0f;
            line(cx, cz, px, pz, endWater, water[downstream], endFlow, accumulation[downstream],
                    endDischarge, endDischarge, endGrade, grade[downstream], 0, 0,
                    endConf, dConf, endTilt, dTilt, x, z, result);
        }
        commitSegment(result);
    }

    private void line(float ax, float az, float bx, float bz, float startWater, float endWater,
                      float startFlow, float endFlow, float startDischarge, float endDischarge,
                      float startGrade, float endGrade, float startBend, float endBend,
                      float startConf, float endConf, float startTilt, float endTilt,
                      float x, float z, Sample result) {
        float dx = bx - ax, dz = bz - az;
        float lengthSquared = dx * dx + dz * dz;
        if (lengthSquared < 0.000001f) return;
        float t = Math.clamp(((x - ax) * dx + (z - az) * dz) / lengthSquared, 0, 1);
        float distance = (float) Math.hypot(x - ax - t * dx, z - az - t * dz) * spacing;
        if (distance >= result.segDist) return;
        float length = (float) Math.sqrt(lengthSquared);
        result.segDist = distance;
        result.segWater = lerp(startWater, endWater, t);
        result.segX = originX + (ax + t * dx) * spacing;
        result.segZ = originZ + (az + t * dz) * spacing;
        result.segFlowX = dx / length;
        result.segFlowZ = dz / length;
        result.segSignedDist = (dx * (z - az) - dz * (x - ax)) / length * spacing;
        result.segFlow = lerp(startFlow, endFlow, t);
        result.segDischarge = lerp(startDischarge, endDischarge, t);
        result.segGrade = lerp(startGrade, endGrade, t);
        result.segBend = lerp(startBend, endBend, t);
        result.segConf = lerp(startConf, endConf, t);
        result.segTilt = lerp(startTilt, endTilt, t);
    }

    private static void commitSegment(Sample result) {
        float distance = result.segDist;
        if (!Float.isFinite(distance)) return;
        if (distance < result.riverDistance) {
            writePrimary(result, distance, result.segWater, result.segFlow, result.segDischarge,
                    result.segGrade, result.segBend, result.segFlowX, result.segFlowZ,
                    result.segSignedDist, result.segX, result.segZ, result.segConf, result.segTilt);
        }
        if (distance > 260f) return;
        int count = result.reachCount;
        if (count < Sample.MAX_REACHES) {
            writeReach(result, count, distance, result.segWater, result.segDischarge,
                    result.segGrade, result.segBend, result.segSignedDist, result.segConf, result.segTilt,
                    result.segX, result.segZ, result.segFlowX, result.segFlowZ);
            result.reachCount = count + 1;
            if (result.reachCount == Sample.MAX_REACHES) updateMaxReachDistance(result);
            return;
        }
        if (distance >= result.maxReachDistance) return;
        int worst = 0;
        float worstDist = result.reachDistance[0];
        for (int i = 1; i < Sample.MAX_REACHES; i++) {
            if (result.reachDistance[i] > worstDist) {
                worstDist = result.reachDistance[i];
                worst = i;
            }
        }
        if (distance < worstDist) {
            writeReach(result, worst, distance, result.segWater, result.segDischarge,
                    result.segGrade, result.segBend, result.segSignedDist, result.segConf, result.segTilt,
                    result.segX, result.segZ, result.segFlowX, result.segFlowZ);
            updateMaxReachDistance(result);
        }
    }

    private static void writePrimary(Sample r, float d, float w, float acc, float q, float g, float b,
                                     float fx, float fz, float sd, float rx, float rz, float c, float t) {
        r.riverDistance = d; r.riverLevel = w; r.accumulation = acc; r.discharge = q;
        r.grade = g; r.bend = b; r.flowX = fx; r.flowZ = fz; r.signedDistance = sd;
        r.riverX = rx; r.riverZ = rz; r.confinement = c; r.bankTilt = t;
    }

    private static void writeReach(Sample r, int slot, float d, float w, float q, float g, float b,
                                   float sd, float c, float t, float rx, float rz, float fx, float fz) {
        r.reachDistance[slot] = d; r.reachWater[slot] = w;
        r.reachDischarge[slot] = q; r.reachGrade[slot] = g; r.reachBend[slot] = b;
        r.reachSignedDistance[slot] = sd; r.reachConfinement[slot] = c; r.reachBankTilt[slot] = t;
        r.reachX[slot] = rx; r.reachZ[slot] = rz; r.reachFlowX[slot] = fx; r.reachFlowZ[slot] = fz;
    }

    private static void updateMaxReachDistance(Sample r) {
        float m = r.reachDistance[0];
        for (int i = 1; i < Sample.MAX_REACHES; i++) {
            if (r.reachDistance[i] > m) m = r.reachDistance[i];
        }
        r.maxReachDistance = m;
    }

    public boolean channel(int node) { return riversEnabled && land[node] && (varied ? discharge[node] : accumulation[node]) >= channelThreshold; }
    public int parent(int node) { return parent[node]; }
    public int accumulation(int node) { return accumulation[node]; }
    public float waterHeight(int node) { return water[node]; }
    public float spillHeight(int node) { return filled[node]; }
    public float rawHeight(int node) { return height[node]; }
    public boolean land(int node) { return land[node]; }
    public int nodeCount() { return height.length; }
    public int lakeCount() { return lakeCount; }
    public int channelThreshold() { return channelThreshold; }
    public int mainThreshold() { return mainThreshold; }
    public float discharge(int node) { return discharge[node]; }
    public float runoff(int node) { return runoff[node]; }

    private float heightAt(float x, float z) {
        float gx = Math.clamp(x, 0, size - 1), gz = Math.clamp(z, 0, size - 1);
        int ix = Math.min(size - 2, (int) gx), iz = Math.min(size - 2, (int) gz);
        int a = iz * size + ix;
        return bilerp(height[a], height[a + 1], height[a + size], height[a + size + 1], gx - ix, gz - iz);
    }

    private float edgeLength(int a, int b) {
        return (float) Math.hypot(a % size - b % size, a / size - b / size) * spacing;
    }

    /**
     * Precomputes continental orographic lift (+, windward) and rain shadow (-, leeward)
     * along latitude-banded prevailing winds using the basin's actual elevation relief.
     */
    private float[] computeRainShadow(int seed) {
        int count = height.length;
        float[] raw = new float[count];
        if (spacing <= 0 || size < 5) return raw;
        double phase = (seed & 0xFFFF) * (Math.PI * 2.0 / 65536.0);
        int reach = Math.clamp(Math.round(520f / spacing), 2, 7);
        for (int z = 0; z < size; z++) {
            float worldZ = originZ + z * spacing;
            // Alternating trade-wind / westerly belts (~18,000-block half-wavelength), softly warped.
            float wind = (float) Math.tanh(2.2 * Math.sin(worldZ * 0.00018 + phase));
            int stepDir = wind >= 0 ? 1 : -1;
            float windStrength = Math.abs(wind);
            if (windStrength < 0.05f) continue;
            for (int x = 0; x < size; x++) {
                int i = z * size + x;
                if (!land[i]) continue;
                float h = height[i];
                float upwindBarrier = 0f;
                float downwindRise = 0f;
                for (int k = 1; k <= reach; k++) {
                    float w = 1f - (k - 1f) / (reach + 1f);
                    int ux = x - stepDir * k;
                    if (ux >= 0 && ux < size) {
                        int ui = z * size + ux;
                        float diff = height[ui] - Math.max(h, seaLevel + 14f);
                        float boost = (mountains != null && mountains[ui] > 0) ? 1.35f : 0.85f;
                        if (diff > 10f) {
                            upwindBarrier = Math.max(upwindBarrier, (diff - 10f) * w * boost);
                        }
                    }
                    int dx = x + stepDir * k;
                    if (dx >= 0 && dx < size) {
                        int di = z * size + dx;
                        float diff = height[di] - h;
                        float boost = (mountains != null && mountains[di] > 0) ? 1.25f : 0.75f;
                        if (diff > 10f) {
                            downwindRise = Math.max(downwindRise, (diff - 10f) * w * boost);
                        }
                    }
                }
                float wetLift = Math.clamp(downwindRise / 44f, 0f, 1f);
                float dryShadow = Math.clamp(upwindBarrier / 40f, 0f, 1f);
                raw[i] = Math.clamp((wetLift * 0.85f - dryShadow * 1.05f) * windStrength, -1f, 1f);
            }
        }
        float[] smoothed = new float[count];
        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                float sum = 0f;
                float wSum = 0f;
                for (int dz = -1; dz <= 1; dz++) {
                    int nz = z + dz;
                    if (nz < 0 || nz >= size) continue;
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        if (nx < 0 || nx >= size) continue;
                        float w = (dx == 0 && dz == 0) ? 4f : (dx == 0 || dz == 0) ? 2f : 1f;
                        sum += raw[nz * size + nx] * w;
                        wSum += w;
                    }
                }
                smoothed[z * size + x] = wSum > 0 ? sum / wSum : 0f;
            }
        }
        return smoothed;
    }

    private static float bilerp(float a, float b, float c, float d, float x, float z) {
        return lerp(lerp(a, b, x), lerp(c, d, x), z);
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float random(int seed, int index) {
        int value = seed ^ index * 0x9e3779b9;
        value ^= value >>> 16;
        value *= 0x7feb352d;
        value ^= value >>> 15;
        value *= 0x846ca68b;
        return (value >>> 8 & 0xffffff) / (float) 0x1000000;
    }
}
