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
        public float localRelief, terrainPosition;
        public float mountainWeight;
        private final int[] candidates = new int[8];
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
    private final int[] parent;
    private final int[] accumulation;
    private final float[] runoff;
    private final float[] discharge;
    private final float[] grade;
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
        findNearestWater();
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
        int candidates = 0;
        for (int corner = 0; corner < 4; corner++) {
            int i = a + (corner & 1) + (corner >>> 1) * size;
            result.candidates[candidates++] = i;
            if (lake[i] >= 0 && result.filledHeight - result.height > 0.15f
                    && result.height < filled[i] - 0.15f) {
                if (!Float.isFinite(result.lakeLevel) || filled[i] < result.lakeLevel) result.lakeLevel = filled[i];
            }
            if (nearestWater[i] >= 0) {
                int nearest = nearestWater[i];
                double dx = gx - nearest % size, dz = gz - nearest / size;
                result.waterDistance = Math.min(result.waterDistance, (float) Math.hypot(dx, dz) * spacing);
                boolean seen = false;
                for (int j = 0; j < candidates; j++) if (result.candidates[j] == nearest) seen = true;
                if (!seen && candidates < result.candidates.length) result.candidates[candidates++] = nearest;
            }
        }
        for (int i = 0; i < candidates; i++) {
            int node = result.candidates[i];
            segment(node, gx, gz, result);
            int nx = node % size, nz = node / size;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    int cx = nx + dx, cz = nz + dz;
                    if ((dx == 0 && dz == 0) || cx < 0 || cz < 0 || cx >= size || cz >= size) continue;
                    int child = cz * size + cx;
                    if (parent[child] == node) segment(child, gx, gz, result);
                }
            }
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
        if (varied && Float.isFinite(result.riverDistance)) {
            float rx = (result.riverX - originX) / spacing, rz = (result.riverZ - originZ) / spacing;
            float nx = -result.flowZ * 0.75f, nz = result.flowX * 0.75f;
            float center = heightAt(rx, rz), left = heightAt(rx + nx, rz + nz), right = heightAt(rx - nx, rz - nz);
            result.confinement = Math.clamp(((left + right) * 0.5f - center) / (spacing * 0.5f), 0, 1);
            result.bankTilt = Math.clamp((left - right) / spacing, -1, 1);
        }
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
        float nx = node % size, nz = node / size;
        float px = downstream % size, pz = downstream / size;
        boolean hasUpstream = tributaries[node] == 1;
        int child = upstream[node];
        float ax = hasUpstream ? (nx + child % size) * 0.5f : nx;
        float az = hasUpstream ? (nz + child / size) * 0.5f : nz;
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
        float turn = 0;
        if (hasUpstream) {
            float ix = nx - child % size, iz = nz - child / size, ox = px - nx, oz = pz - nz;
            turn = (ix * oz - iz * ox) / (float) Math.sqrt((ix * ix + iz * iz) * (ox * ox + oz * oz));
        }
        if (hasUpstream) {
            float previousX = ax, previousZ = az;
            for (int step = 1; step <= 6; step++) {
                float t = step / 6f, s = 1 - t;
                float nextX = s * s * ax + 2 * s * t * nx + t * t * cx;
                float nextZ = s * s * az + 2 * s * t * nz + t * t * cz;
                line(previousX, previousZ, nextX, nextZ,
                        lerp(startWater, endWater, (step - 1) / 6f), lerp(startWater, endWater, t),
                        lerp(startFlow, endFlow, (step - 1) / 6f), lerp(startFlow, endFlow, t),
                        lerp(startDischarge, endDischarge, (step - 1) / 6f), lerp(startDischarge, endDischarge, t),
                        lerp(startGrade, endGrade, (step - 1) / 6f), lerp(startGrade, endGrade, t),
                        turn * 4 * ((step - 1) / 6f) * (1 - (step - 1) / 6f), turn * 4 * t * (1 - t), x, z, result);
                previousX = nextX;
                previousZ = nextZ;
            }
        } else {
            line(ax, az, cx, cz, startWater, endWater, startFlow, endFlow,
                    startDischarge, endDischarge, startGrade, endGrade, 0, 0, x, z, result);
        }
        if (continues && tributaries[downstream] != 1) {
            line(cx, cz, px, pz, endWater, water[downstream], endFlow, accumulation[downstream],
                    endDischarge, endDischarge, endGrade, grade[downstream], 0, 0, x, z, result);
        }
    }

    private void line(float ax, float az, float bx, float bz, float startWater, float endWater,
                      float startFlow, float endFlow, float startDischarge, float endDischarge,
                      float startGrade, float endGrade, float startBend, float endBend, float x, float z, Sample result) {
        float dx = bx - ax, dz = bz - az;
        float lengthSquared = dx * dx + dz * dz;
        if (lengthSquared < 0.000001f) return;
        float t = Math.clamp(((x - ax) * dx + (z - az) * dz) / lengthSquared, 0, 1);
        float distance = (float) Math.hypot(x - ax - t * dx, z - az - t * dz) * spacing;
        if (distance >= result.riverDistance) return;
        result.riverDistance = distance;
        result.riverLevel = lerp(startWater, endWater, t);
        result.accumulation = lerp(startFlow, endFlow, t);
        result.discharge = lerp(startDischarge, endDischarge, t);
        result.grade = lerp(startGrade, endGrade, t);
        result.bend = lerp(startBend, endBend, t);
        float length = (float) Math.sqrt(lengthSquared);
        result.flowX = dx / length;
        result.flowZ = dz / length;
        result.signedDistance = (dx * (z - az) - dz * (x - ax)) / length * spacing;
        result.riverX = originX + (ax + t * dx) * spacing;
        result.riverZ = originZ + (az + t * dz) * spacing;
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
