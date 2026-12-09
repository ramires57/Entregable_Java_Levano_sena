package streamflix;

import java.util.Random;

public final class Config {
    public static final long RANDOM_SEED = 42L;
    public static final int USER_COUNT = 2000;
    public static final int MOVIE_COUNT = 500;
    public static final int TARGET_INTERACTION_COUNT = 60_000;
    public static final int LATENT_PROFILES = 5;
    public static final double RATING_NOISE_STD_DEV = 0.8;
    public static final int ALPHA_K = 20;
    public static final int MAX_GRAPH_DEPTH = 2;
    public static final double DECAY_FACTOR = 0.5;
    public static final int MAX_TREE_DEPTH = 5;
    public static final int TOP_N = 10;
    public static final int CROSS_VALIDATION_FOLDS = 5;
    public static final double TRAIN_RATIO = 0.80;

    private Config() {
    }

    public static Random newRandom() {
        return new Random(RANDOM_SEED);
    }
}
