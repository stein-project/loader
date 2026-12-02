/**
 * The API's event dispatcher: the firing methods the Loader calls from the game's hooks, each one
 * filling its point's reused event and handing it to the listeners ({@link Point#post}).
 */
final class Bus extends EventBus {

    static {
        install(new Bus());
    }

    private Bus() {}

    @Override
    public void host(EventHost host) {
        Points.host(host);
    }

    @Override
    public <E extends Event> Subscription register(
            Class<E> type, EventListener<? super E> listener, int priority, int owner, String ownerId) {
        return Points.of(type).add(listener, priority, owner, ownerId);
    }

    @Override
    public void suspend(Set<String> ownerIds) {
        Points.suspend(ownerIds);
    }

    @Override
    public void removeOwner(String ownerId) {
        for (Point<?> p : Point.all()) {
            p.removeOwner(ownerId);
        }
    }

    @Override
    public boolean any(Class<? extends Event> type) {
        return Points.of(type).any();
    }

    @Override
    public List<String> listeners(Class<? extends Event> type) {
        List<String> out = new ArrayList<>();
        for (Entry e : Points.of(type).entries()) {
            out.add(e.ownerId + ":" + e.priority);
        }
        return out;
    }
