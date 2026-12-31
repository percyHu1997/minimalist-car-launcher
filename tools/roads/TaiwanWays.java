import java.io.*;
import java.util.*;
import org.mapsforge.map.reader.MapFile;
import org.mapsforge.core.model.Tile;
import static org.mapsforge.core.util.MercatorProjection.*;
/** Stream the highest-detail map blocks once. Discard labels, POIs and all non-road features. */
public class TaiwanWays {
    public static void main(String[] args) throws IOException {
        var file = new MapFile(args[0]);
        var b = file.boundingBox();
        byte z=14;
        int x0=longitudeToTileX(b.minLongitude,z),x1=longitudeToTileX(b.maxLongitude,z);
        int y0=latitudeToTileY(b.maxLatitude,z),y1=latitudeToTileY(b.minLatitude,z);
        var keep=Set.of("highway","ref","name","bridge","expressway","motorroad","access","motor_vehicle","area");
        var out=new DataOutputStream(new BufferedOutputStream(System.out));
        for (int y=y0;y<=y1;y++) for(int x=x0;x<=x1;x++) {
            var result=file.readMapData(new Tile(x,y,z,256));
            if (result == null) throw new IOException("Read failed at "+x+","+y);
            for (var way:result.ways) {
                StringBuilder tag=new StringBuilder();
                boolean road=false;
                for (var t:way.tags) {
                    if (!keep.contains(t.key)) continue;
                    if (t.key.equals("highway")) road=true;
                    tag.append(t.key).append('=').append(t.value).append('\t');
                }
                if (!road) continue;
                var tags=tag.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                for (var line:way.latLongs) {
                    if (line.length<2) continue;
                    out.writeInt(tags.length);
                    out.write(tags);
                    out.writeInt(line.length);
                    for(var pt:line) {
                        out.writeInt((int)Math.round(pt.longitude*1e6));
                        out.writeInt((int)Math.round(pt.latitude*1e6));
                    }
                }
            }
        }
        out.writeInt(0);
        out.flush();
        file.close();
    }
}
