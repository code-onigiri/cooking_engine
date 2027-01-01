package cooking.engine;

public final class TestAccuracy599 {
    public static void main(String[] args) throws Exception {
        Accuracy599.run();
        var substitute = TestCraft59.make("layer jp01034 40;layer tofu 60;press p1 35;layer loaf 40");
        var ranked = substitute.candidates();
        assert ranked.getFirst().name().equals("ハンバーガー") : ranked;
        assert ranked.stream().skip(1).anyMatch(c -> c.name().equals("サンドイッチ")) : ranked;
        var separated = TestCraft59.make("layer loaf 50 8 16;layer ham 30 23 16;layer loaf 50 8 16");
        assert separated.candidates().isEmpty() : separated.candidates();
        TestCraft59.reject(separated, "layer ham -30");
    }
}
