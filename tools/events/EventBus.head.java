/**
 * The typed event dispatcher as the Loader drives it: installing its host, registering listeners
 * on behalf of a mod (the adapter of the older {@code SteinMod} callbacks, the Lens), suspending
 * owners, and firing each point from the game's hooks.
 *
 * <p><b>Not for mods.</b> Mods listen with {@code Events.on}. Each firing method returns at once
 * when nobody listens; otherwise it fills the point's reused event, hands it to the listeners in
 * order and returns what they left (see each event's contract).
 */
@Experimental(since = "0.2.0")
public abstract class EventBus {

    /** What {@link #screenOpen} returns when a listener cancelled: keep the current screen. */
    public static final Object KEEP_SCREEN = new Object();

    /** What {@link #blockModelSelect} returns when a listener hid the block. */
    public static final Object HIDDEN_BLOCK = new Object();

    private static volatile EventBus instance;

    /** Only the API's own dispatcher. */
    protected EventBus() {}

    /** The dispatcher. */
    public static EventBus get() {
        if (instance == null) {
            try {
                Class.forName(
                        "dev.xavier.stein.loader.api.event.Bus", true, EventBus.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("the event dispatcher is missing", e);
            }
        }
        return instance;
    }

    /** Called once, by the API's dispatcher as it loads. */
    protected static void install(EventBus bus) {
        if (instance == null) {
            instance = bus;
        }
    }

    /** The Loader's side: owners, accounting, hook flags (null: none, as in the tests). */
    public abstract void host(EventHost host);

    /**
     * Registers a listener for an owner the caller names (not found from the calling class).
     *
     * @param owner the host's owner index, or -1
     * @param ownerId the owner's mod id, for the order and for suspending
     */
    public abstract <E extends Event> Subscription register(
            Class<E> type, EventListener<? super E> listener, int priority, int owner, String ownerId);

    /** The owners (mod ids) whose listeners stop firing: replaces the previous set. */
    public abstract void suspend(Set<String> ownerIds);

    /**
     * Removes every listener of an owner (a mod that failed while starting: its index goes to the
     * next mod).
     *
     * @param ownerId the owner's mod id
     */
    public abstract void removeOwner(String ownerId);

    /** Whether anyone listens to this event now. */
    public abstract boolean any(Class<? extends Event> type);

    /** The listeners of an event, in firing order, as "ownerId:priority" (suspended ones too). */
    public abstract List<String> listeners(Class<? extends Event> type);
