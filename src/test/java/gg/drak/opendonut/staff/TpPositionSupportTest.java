package gg.drak.opendonut.staff;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TpPositionSupportTest {
   @Test
   void fourCoordinateArgumentsPreserveTheParsedYaw() {
      Location base = new Location(null, 100.0D, 64.0D, -20.0D, 30.0F, 15.0F);

      TpPositionSupport.ParsedPosition parsed = TpPositionSupport.parsePosition(
         new String[]{"1", "2", "3", "90"},
         base
      );

      assertEquals(1.5D, parsed.x());
      assertEquals(2.0D, parsed.y());
      assertEquals(3.5D, parsed.z());
      assertEquals(90.0F, parsed.yaw());
      assertEquals(15.0F, parsed.pitch());
   }

   @Test
   void relativeCoordinatesUseTheBaseLocation() {
      Location base = new Location(null, 100.0D, 64.0D, -20.0D, 30.0F, 15.0F);

      TpPositionSupport.ParsedPosition parsed = TpPositionSupport.parsePosition(
         new String[]{"~1", "~", "~-2", "~"},
         base
      );

      assertEquals(101.0D, parsed.x());
      assertEquals(64.0D, parsed.y());
      assertEquals(-22.0D, parsed.z());
      assertEquals(30.0F, parsed.yaw());
      assertEquals(15.0F, parsed.pitch());
   }

   @Test
   void nonFiniteCoordinatesAndExtraArgumentsAreRejected() {
      Location base = new Location(null, 100.0D, 64.0D, -20.0D, 30.0F, 15.0F);

      assertFalse(TpPositionSupport.isCoordToken(null));
      assertFalse(TpPositionSupport.isCoordToken("NaN"));
      assertFalse(TpPositionSupport.isCoordToken("Infinity"));
      assertFalse(TpPositionSupport.isCoordToken("~NaN"));
      assertTrue(TpPositionSupport.isCoordToken("~-2.5"));
      assertNull(TpPositionSupport.parsePosition(new String[]{"1", "2", "3", "4", "5", "6"}, base));
   }
}
