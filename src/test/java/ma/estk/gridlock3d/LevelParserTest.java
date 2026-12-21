package ma.estk.gridlock3d;

import ma.estk.gridlock3d.io.LevelFormatException;
import ma.estk.gridlock3d.io.LevelParser;
import ma.estk.gridlock3d.io.LevelRepository;
import ma.estk.gridlock3d.io.LevelValidator;
import ma.estk.gridlock3d.io.LevelWriter;
import ma.estk.gridlock3d.model.Level;
import ma.estk.gridlock3d.model.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LevelParserTest {

    private static final String REFERENCE_LVL = """
            # gridlock level v1
            id: 03
            name: Premier embouteillage
            world: GARDEN
            star3: 25
            star2: 50
            grid:
            AAA...
            ...BCC
            DRRB.E
            D..B.E
            F.GG.E
            FHH...
            """;

    @Test
    void parsesReferenceLevelAndRoundTripsViaWriter() throws Exception {
        Level parsed = LevelParser.parseString(REFERENCE_LVL, "ref.lvl");
        assertEquals(3, parsed.getId());
        assertEquals("Premier embouteillage", parsed.getName());
        assertEquals(World.GARDEN, parsed.getWorld());
        assertEquals(25, parsed.getStar3Sec());
        assertEquals(50, parsed.getStar2Sec());

        Level validated = LevelValidator.validateAndComputeOptimal(parsed);
        assertEquals(4, validated.getOptimalMoves());

        String serialized = LevelWriter.toLvlString(validated);
        Level reparsed = LevelParser.parseString(serialized, "reparsed.lvl");
        assertEquals(parsed.getInitialBoard(), reparsed.getInitialBoard());
    }

    @Test
    void allTwentyOfficialLevelsParseAndAreSolvable() {
        LevelRepository repo = new LevelRepository();
        assertEquals(LevelRepository.TOTAL_OFFICIAL_LEVELS, repo.getAllOfficialLevels().size());
        assertEquals(LevelRepository.GARDEN_LEVEL_COUNT, repo.getLevelsByWorld(World.GARDEN).size());
        assertEquals(10, repo.getLevelsByWorld(World.TOWN).size());

        for (Level lvl : repo.getAllOfficialLevels()) {
            assertTrue(lvl.getOptimalMoves() >= 1, "Niveau non résolu : " + lvl.getId());
        }
        assertEquals(4, repo.getOfficialLevel(3).orElseThrow().getOptimalMoves());
    }

    @Test
    void rejectsMalformedLevelWithClearException() {
        String missingTarget = """
                id: 01
                name: Sans cible
                world: GARDEN
                star3: 10
                star2: 20
                grid:
                AA....
                ......
                ......
                ......
                ......
                ......
                """;
        assertThrows(LevelFormatException.class, () -> LevelParser.parseString(missingTarget, "bad.lvl"));

        String wrongRows = """
                id: 01
                name: Trop court
                world: GARDEN
                star3: 10
                star2: 20
                grid:
                ..RR..
                ......
                """;
        assertThrows(LevelFormatException.class, () -> LevelParser.parseString(wrongRows, "short.lvl"));
    }
}
