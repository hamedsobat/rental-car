import { useCallback, useEffect, useState } from "react";
import {
  ArrowDown,
  ArrowRight,
  ArrowUpRight,
  Bell,
  CalendarDays,
  CarFront,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  CircleHelp,
  LayoutDashboard,
  Leaf,
  LoaderCircle,
  MapPin,
  Menu,
  Plus,
  Search as SearchIcon,
  Settings2,
  ShieldCheck,
  Sparkles,
  Sun,
  X,
} from "lucide-react";
import {
  api,
  ApiError,
  initialPickup,
  money,
  dateLabel,
  type Audit,
  type Booking,
  type Branch,
  type CarType,
  type Fleet,
  type Notice,
  type Search,
  type User,
} from "./api";
import CarIllustration from "./CarIllustration";
import { BookingCard, EmptyState, FleetCard, Modal } from "./components";
import { oidcAuthEnabled } from "./auth";
import SignIn from "./SignIn";

type Tab = "discover" | "reservations" | "fleet";

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [branches, setBranches] = useState<Branch[]>([]);
  const [fleet, setFleet] = useState<Fleet[]>([]);
  const [bookings, setBookings] = useState<Booking[]>([]);
  const [total, setTotal] = useState(0);
  const [upcomingCount, setUpcomingCount] = useState(0);
  const [notices, setNotices] = useState<Notice[]>([]);
  const [audit, setAudit] = useState<Audit[]>([]);
  const [tab, setTab] = useState<Tab>("discover");
  const [pickup, setPickup] = useState(initialPickup);
  const [days, setDays] = useState(3);
  const [branchId, setBranchId] = useState("");
  const [search, setSearch] = useState<Search>(() => ({
    branchId: "",
    startsAt: new Date(initialPickup()).toISOString(),
    days: 3,
  }));
  const [category, setCategory] = useState<CarType | "ALL">("ALL");
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const [refresh, setRefresh] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [toast, setToast] = useState("");
  const [selected, setSelected] = useState<Fleet | null>(null);
  const [bookingKey, setBookingKey] = useState("");
  const [success, setSuccess] = useState<Booking | null>(null);
  const [cancelling, setCancelling] = useState<Booking | null>(null);
  const [managing, setManaging] = useState<Fleet | null>(null);
  const [working, setWorking] = useState(false);
  const [modalError, setModalError] = useState("");
  const [showNotices, setShowNotices] = useState(false);
  const [showHelp, setShowHelp] = useState(false);
  const [mobileMenu, setMobileMenu] = useState(false);
  const [connection, setConnection] = useState(0);

  useEffect(() => {
    if (!oidcAuthEnabled || user) return;
    let active = true;
    api
      .login()
      .then((profile) => {
        if (active) setUser(profile);
      })
      .catch((failure) => {
        if (active)
          setError(
            failure instanceof Error ? failure.message : "Unable to sign in.",
          );
      });
    return () => {
      active = false;
    };
  }, [connection, user]);

  useEffect(() => {
    if (!user) return;
    let active = true;
    setLoading(true);
    api
      .branches()
      .then((locations) => {
        if (!active) return;
        setBranches(locations);
        if (!locations.length) {
          setError("No pickup locations are available yet.");
          setLoading(false);
          return;
        }
        const firstLocation = locations[0].id;
        setBranchId((current) =>
          locations.some((location) => location.id === current)
            ? current
            : firstLocation,
        );
        setSearch((current) => ({
          ...current,
          branchId: locations.some(
            (location) => location.id === current.branchId,
          )
            ? current.branchId
            : firstLocation,
        }));
        setError("");
      })
      .catch(() => {
        if (active) {
          setError(
            "We couldn’t connect to the rental studio. Please check the server and try again.",
          );
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [user, connection]);

  useEffect(() => {
    if (!user || !search.branchId) return;
    let active = true;
    const abort = new AbortController();
    setLoading(true);
    Promise.all([
      api.fleet(search, abort.signal),
      api.bookings(page, status || undefined),
      api.notifications(),
      user.role === "OPERATOR" ? api.audit() : Promise.resolve([]),
    ])
      .then(([cars, reservations, notifications, events]) => {
        if (active) {
          setFleet(cars);
          setBookings(reservations.items);
          setTotal(reservations.total);
          setUpcomingCount(reservations.upcoming ?? 0);
          setNotices(notifications);
          setAudit(events);
          setError("");
        }
      })
      .catch((e) => {
        if (active)
          setError(e instanceof Error ? e.message : "Please try again.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
      abort.abort();
    };
  }, [user, search, page, status, refresh]);

  useEffect(() => {
    if (!user) return;
    let active = true;
    const timer = setInterval(
      () =>
        api
          .notifications()
          .then((updates) => {
            if (active) setNotices(updates);
          })
          .catch(() => {}),
      10000,
    );
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [user]);

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(""), 6000);
    return () => clearTimeout(timer);
  }, [toast]);

  const changeTab = useCallback((next: Tab) => {
    setTab(next);
    setMobileMenu(false);
    setPage(0);
    setStatus("");
  }, []);
  const branch = branches.find((b) => b.id === search.branchId);
  const available = fleet.reduce((sum, car) => sum + car.available, 0);
  const visibleFleet = fleet.filter(
    (car) => category === "ALL" || car.carType === category,
  );

  function applySearch(event: React.FormEvent) {
    event.preventDefault();
    const start = new Date(pickup);
    if (!Number.isFinite(start.getTime()) || days < 1 || days > 365) return;
    setSearch({ branchId, startsAt: start.toISOString(), days });
    setPage(0);
  }

  function signOut() {
    api.logout();
    setUser(null);
    setBranches([]);
    setFleet([]);
    setBookings([]);
    setNotices([]);
    setAudit([]);
    setTotal(0);
    setUpcomingCount(0);
    setBranchId("");
    setSearch((current) => ({ ...current, branchId: "" }));
    setTab("discover");
    setPage(0);
    setStatus("");
    setError("");
    setToast("");
    setSelected(null);
    setSuccess(null);
    setCancelling(null);
    setManaging(null);
    setShowNotices(false);
    setShowHelp(false);
    setMobileMenu(false);
  }

  async function confirmBooking() {
    if (!selected) return;
    setWorking(true);
    setModalError("");
    try {
      const reservation = await api.reserve(
        search,
        selected.carType,
        bookingKey,
      );
      setSuccess(reservation);
      setSelected(null);
      setRefresh((r) => r + 1);
    } catch (e) {
      setModalError((e as Error).message);
      if (e instanceof ApiError && e.status === 409) setRefresh((r) => r + 1);
    } finally {
      setWorking(false);
    }
  }

  async function confirmCancellation() {
    if (!cancelling) return;
    setWorking(true);
    setModalError("");
    try {
      await api.cancel(cancelling.id);
      setCancelling(null);
      setToast("Reservation cancelled. Your plans can always change.");
      setRefresh((r) => r + 1);
    } catch (e) {
      setModalError((e as Error).message);
    } finally {
      setWorking(false);
    }
  }

  if (!user) {
    return (
      <SignIn
        connectionError={error}
        onSignIn={async (credentials) => {
          const profile = await api.login(credentials);
          setError("");
          setUser(profile);
        }}
      />
    );
  }

  return (
    <div className="app-shell">
      {mobileMenu && (
        <button
          className="sidebar-scrim"
          aria-label="Close navigation"
          onClick={() => setMobileMenu(false)}
        />
      )}
      <aside className={`sidebar ${mobileMenu ? "open" : ""}`}>
        <a
          className="brand"
          href="#"
          onClick={(e) => {
            e.preventDefault();
            changeTab("discover");
          }}
        >
          drive<span>®</span>
          <i />
        </a>
        <div className="brand-caption">MAKE ROOM FOR THE JOURNEY</div>
        <div className="workspace-label">YOUR WORKSPACE</div>
        <nav aria-label="Main navigation">
          <button
            className={tab === "discover" ? "active" : ""}
            onClick={() => changeTab("discover")}
          >
            <LayoutDashboard size={18} />
            Discover
            <span className="nav-dot" />
          </button>
          <button
            className={tab === "reservations" ? "active" : ""}
            onClick={() => changeTab("reservations")}
          >
            <CalendarDays size={18} />
            Reservations
            {total > 0 && <span className="nav-count">{total}</span>}
          </button>
          {user?.role === "OPERATOR" && (
            <button
              className={tab === "fleet" ? "active" : ""}
              onClick={() => changeTab("fleet")}
            >
              <Settings2 size={18} />
              Fleet studio
            </button>
          )}
        </nav>
        <div className="sidebar-note">
          <div className="little-sun">
            <Sun size={21} />
          </div>
          <h3>A change of scenery?</h3>
          <p>The best stories start with a little detour.</p>
          <button
            onClick={() => {
              changeTab("discover");
              document
                .getElementById("fleet-heading")
                ?.scrollIntoView({ behavior: "smooth" });
            }}
          >
            Find your drive <ArrowUpRight size={15} />
          </button>
        </div>
        <div className="sidebar-bottom">
          <button onClick={() => setShowHelp(true)}>
            <CircleHelp size={17} />A little help
          </button>
          <div className="workspace-status">
            <span /> LIVE WORKSPACE
          </div>
          <p>Thoughtfully built. Ready to explore.</p>
        </div>
      </aside>

      <div className="main-shell">
        <header className="topbar">
          <div className="breadcrumb">
            <button
              className="icon-button mobile-toggle"
              aria-label="Open navigation"
              onClick={() => setMobileMenu(true)}
            >
              <Menu size={21} />
            </button>
            <span>Workspace</span>
            <ChevronRight size={13} />
            <strong>
              {tab === "discover"
                ? "Discover"
                : tab === "fleet"
                  ? "Fleet studio"
                  : "Reservations"}
            </strong>
          </div>
          <div className="topbar-right">
            <span className="local-date">
              {new Intl.DateTimeFormat("en-GB", {
                day: "numeric",
                month: "long",
                year: "numeric",
              }).format(new Date())}
            </span>
            <div className="notice-wrapper">
              <button
                className="icon-button notification-button"
                aria-label="Notifications"
                aria-expanded={showNotices}
                onClick={() => setShowNotices(!showNotices)}
              >
                <Bell size={19} />
                {notices.length > 0 && <i />}
              </button>
              {showNotices && (
                <div className="notice-popover">
                  <h3>Your updates</h3>
                  {notices.length ? (
                    notices.map((n) => (
                      <p key={n.id}>
                        <Check size={14} />
                        {n.message}
                      </p>
                    ))
                  ) : (
                    <p>Your journey updates will appear here.</p>
                  )}
                </div>
              )}
            </div>
            <div className="topbar-divider" />
            <div className="avatar">
              {user?.name
                .split(" ")
                .map((s) => s[0])
                .join("") || "D"}
            </div>
            <div className="user-name">
              <strong>{user?.name || "Welcome"}</strong>
              <span>
                {user?.role === "OPERATOR"
                  ? "Fleet operator"
                  : "Your personal workspace"}
              </span>
            </div>
          </div>
        </header>

        <main>
          <div className="page-intro">
            <div>
              <div className="eyebrow greeting">
                A LITTLE FREEDOM, ON FOUR WHEELS
              </div>
              <h1>
                {tab === "discover"
                  ? `Good to see you${user ? `, ${user.name.split(" ")[0]}` : ""}.`
                  : tab === "fleet"
                    ? "Keep every journey moving."
                    : "Your journeys, all together."}
              </h1>
              <p>
                {tab === "discover"
                  ? "Somewhere to be. Or nowhere in particular. Let’s find your drive."
                  : tab === "fleet"
                    ? "Thoughtful fleet management, with every commitment protected."
                    : "The plans you’re looking forward to. And the places you’ve been."}
              </p>
            </div>
            {!oidcAuthEnabled && (
              <button
                className="role-button"
                disabled={working || !user}
                onClick={signOut}
              >
                <ShieldCheck size={15} />
                Sign out
                <ArrowUpRight size={14} />
              </button>
            )}
          </div>

          {error && (
            <div className="error-banner" role="alert">
              <span>{error}</span>
              <button
                onClick={() => {
                  setConnection((current) => current + 1);
                  setRefresh((current) => current + 1);
                }}
              >
                Try again <ArrowRight size={15} />
              </button>
            </div>
          )}

          {tab === "discover" && (
            <section className="hero">
              <div className="hero-copy">
                <span className="hero-kicker">
                  <span /> EVERYDAY ESCAPES, ELEVATED
                </span>
                <h2>
                  Make room
                  <br />
                  for the <em>journey.</em>
                </h2>
                <p>
                  Good cars. Simple plans. A little more possibility.
                  <br className="desktop-break" /> Your next chapter starts
                  here.
                </p>
                <a href="#fleet-heading" className="hero-link">
                  Explore the collection <ArrowRight size={17} />
                </a>
              </div>
              <div className="hero-visual">
                <div className="orbit orbit-one" />
                <div className="orbit orbit-two" />
                <div className="orbit orbit-three" />
                <span className="hero-coordinate">
                  50°03′ N &nbsp; 19°56′ E
                </span>
                <CarIllustration hero />
                <div className="hero-caption">
                  <span>THE EVERYDAY, REIMAGINED</span>
                  <span>01 — 03</span>
                </div>
              </div>
            </section>
          )}

          {tab !== "reservations" && (
            <>
              <div className="stats-row">
                <div>
                  <span className="stat-icon sage">
                    <CarFront size={21} />
                  </span>
                  <div>
                    <span>Ready for your dates</span>
                    <strong>
                      {loading ? "—" : available}
                      <small>cars available</small>
                    </strong>
                  </div>
                  <span className="stat-note">
                    <span /> Live availability
                  </span>
                </div>
                <div>
                  <span className="stat-icon sand">
                    <CalendarDays size={21} />
                  </span>
                  <div>
                    <span>
                      {user?.role === "OPERATOR"
                        ? "Upcoming reservations"
                        : "Your next adventures"}
                    </span>
                    <strong>
                      {loading ? "—" : upcomingCount}
                      <small>
                        upcoming {upcomingCount === 1 ? "journey" : "journeys"}
                      </small>
                    </strong>
                  </div>
                  <button
                    className="stat-arrow"
                    aria-label="View reservations"
                    onClick={() => changeTab("reservations")}
                  >
                    <ArrowUpRight size={21} />
                  </button>
                </div>
                <div>
                  <span className="stat-icon lavender">
                    <ShieldCheck size={21} />
                  </span>
                  <div>
                    <span>A little peace of mind</span>
                    <strong className="stat-text">All taken care of</strong>
                    <small>Clear pricing. Flexible plans.</small>
                  </div>
                </div>
              </div>

              <section className="collection">
                <div className="section-heading">
                  <div>
                    <div className="eyebrow">CHOOSE YOUR OWN DIRECTION</div>
                    <h2 id="fleet-heading">
                      {tab === "fleet"
                        ? "Your fleet, at a glance."
                        : "Find your kind of drive."}
                    </h2>
                  </div>
                  <span className="collection-count">
                    Three ways to get away <ArrowDown size={16} />
                  </span>
                </div>
                <form className="search-panel" onSubmit={applySearch}>
                  <label className="branch-field">
                    <MapPin size={19} />
                    <span>
                      <small>PICKUP LOCATION</small>
                      <select
                        aria-label="Pickup location"
                        value={branchId}
                        onChange={(e) => setBranchId(e.target.value)}
                      >
                        {branches.length ? (
                          branches.map((b) => (
                            <option key={b.id} value={b.id}>
                              {b.name}
                            </option>
                          ))
                        ) : (
                          <option value="">Choose a pickup location</option>
                        )}
                      </select>
                    </span>
                    <ChevronDown size={14} />
                  </label>
                  <label>
                    <CalendarDays size={19} />
                    <span>
                      <small>PICKUP DATE & TIME</small>
                      <input
                        aria-label="Pickup date and time"
                        required
                        type="datetime-local"
                        value={pickup}
                        onChange={(e) => setPickup(e.target.value)}
                      />
                    </span>
                  </label>
                  <label className="days-field">
                    <Sun size={19} />
                    <span>
                      <small>A LITTLE TIME AWAY</small>
                      <span className="days-input">
                        <input
                          aria-label="Number of days"
                          required
                          type="number"
                          min="1"
                          max="365"
                          value={days}
                          onChange={(e) => setDays(Number(e.target.value))}
                        />
                        <span>{days === 1 ? "day" : "days"}</span>
                      </span>
                    </span>
                  </label>
                  <button className="search-button" disabled={loading}>
                    <SearchIcon size={17} />
                    Find a car
                  </button>
                </form>
                <div className="collection-toolbar">
                  <div
                    className="category-tabs"
                    aria-label="Vehicle categories"
                  >
                    {(["ALL", "SEDAN", "SUV", "VAN"] as const).map((type) => (
                      <button
                        key={type}
                        aria-pressed={category === type}
                        className={category === type ? "selected" : ""}
                        onClick={() => setCategory(type)}
                      >
                        {type === "ALL"
                          ? "All vehicles"
                          : type === "SEDAN"
                            ? "Sedan"
                            : type === "VAN"
                              ? "Van"
                              : "SUV"}
                        {type === "ALL" && <span>3</span>}
                      </button>
                    ))}
                  </div>
                  <span className="results-location">
                    <MapPin size={13} />
                    {branch?.city || "Kraków"} <span>·</span> {search.days}{" "}
                    {search.days === 1 ? "day" : "days"}
                  </span>
                </div>
                <div className="fleet-grid" aria-busy={loading}>
                  {loading && !fleet.length
                    ? [1, 2, 3].map((n) => (
                        <div key={n} className="skeleton-card" />
                      ))
                    : visibleFleet.map((car) => (
                        <FleetCard
                          key={car.carType}
                          car={car}
                          days={search.days}
                          onReserve={() => {
                            setSelected(car);
                            setBookingKey(crypto.randomUUID());
                            setModalError("");
                          }}
                          onManage={
                            tab === "fleet"
                              ? () => {
                                  setManaging(car);
                                  setModalError("");
                                }
                              : undefined
                          }
                        />
                      ))}
                </div>
                {!loading && !fleet.length && !error && (
                  <EmptyState title="No cars found">
                    Choose another pickup location to explore the collection.
                  </EmptyState>
                )}
                <div className="collection-footnote">
                  <Leaf size={15} />
                  <span>A considered fleet. A lighter footprint.</span>
                  <span className="timezone-note">
                    Pickup shown in your local time. Each rental day is 24
                    hours.
                  </span>
                </div>
              </section>
            </>
          )}

          {tab === "reservations" && (
            <section className="reservations-section">
              <div className="reservations-toolbar">
                <div className="category-tabs">
                  {[
                    ["", "All journeys"],
                    ["CONFIRMED", "Confirmed"],
                    ["CANCELLED", "Cancelled"],
                  ].map(([value, label]) => (
                    <button
                      key={value}
                      className={status === value ? "selected" : ""}
                      onClick={() => {
                        setStatus(value);
                        setPage(0);
                      }}
                    >
                      {label}
                    </button>
                  ))}
                </div>
                <button
                  className="primary-button"
                  onClick={() => changeTab("discover")}
                >
                  <Plus size={16} />
                  Plan a new journey
                </button>
              </div>
              {loading ? (
                <div className="loading-area">
                  <LoaderCircle className="spin" />
                  Getting your journeys ready…
                </div>
              ) : bookings.length ? (
                <div className="bookings-list">
                  {bookings.map((booking) => (
                    <BookingCard
                      key={booking.id}
                      booking={booking}
                      onCancel={() => {
                        setCancelling(booking);
                        setModalError("");
                      }}
                    />
                  ))}
                </div>
              ) : (
                <EmptyState title="A new chapter awaits">
                  Your reservations will live here. Find a car and make your
                  first plan.
                </EmptyState>
              )}
              {total > 8 && (
                <div className="pagination">
                  <span>
                    {page * 8 + 1}–{Math.min((page + 1) * 8, total)} of {total}{" "}
                    journeys
                  </span>
                  <button
                    className="icon-button"
                    aria-label="Previous page"
                    disabled={!page}
                    onClick={() => setPage((p) => p - 1)}
                  >
                    <ChevronLeft size={18} />
                  </button>
                  <button
                    className="icon-button"
                    aria-label="Next page"
                    disabled={(page + 1) * 8 >= total}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    <ChevronRight size={18} />
                  </button>
                </div>
              )}
            </section>
          )}

          {tab === "fleet" && (
            <section className="audit-panel">
              <div className="section-heading">
                <div>
                  <div className="eyebrow">EVERY CHANGE, ACCOUNTED FOR</div>
                  <h2>Studio activity</h2>
                </div>
                <ShieldCheck size={22} />
              </div>
              {audit.slice(0, 8).map((event) => (
                <div className="audit-row" key={event.id}>
                  <span className="audit-dot" />
                  <div>
                    <strong>
                      {event.action.toLowerCase().replaceAll("_", " ")}
                    </strong>
                    <span>
                      {event.actorId === user.id ? user.name : event.actorId}
                    </span>
                  </div>
                  <time>
                    {new Date(event.createdAt).toLocaleString("en-GB", {
                      day: "numeric",
                      month: "short",
                      hour: "2-digit",
                      minute: "2-digit",
                    })}
                  </time>
                </div>
              ))}
            </section>
          )}

          {tab === "discover" && (
            <section className="bottom-note">
              <div className="note-mark">
                <Sparkles size={20} />
              </div>
              <div>
                <h3>Less planning. More living.</h3>
                <p>
                  Transparent pricing, easy reservations, and the freedom to
                  change your plans.
                </p>
              </div>
              <button className="text-button" onClick={() => setShowHelp(true)}>
                The Drive way <ArrowUpRight size={16} />
              </button>
            </section>
          )}
          <footer>
            <span>© {new Date().getFullYear()} Drive Rental Studio</span>
            <span>
              Made for wherever life takes you.{" "}
              <span className="footer-flower">✳</span>
            </span>
          </footer>
        </main>
      </div>

      {selected && (
        <Modal
          title="Your next journey"
          onClose={() => {
            if (!working) setSelected(null);
          }}
        >
          <div className={`modal-car ${selected.carType.toLowerCase()}`}>
            <CarIllustration type={selected.carType} />
          </div>
          <div className="modal-content">
            <span className="eyebrow">A GOOD CHOICE</span>
            <h3>{selected.name}</h3>
            <p className="modal-description">{selected.description}</p>
            <div className="booking-summary">
              <div>
                <span>Pickup location</span>
                <strong>{branch?.name}</strong>
              </div>
              <div>
                <span>Pickup</span>
                <strong>
                  {dateLabel(search.startsAt)} ·{" "}
                  {new Date(search.startsAt).toLocaleTimeString("en-GB", {
                    hour: "2-digit",
                    minute: "2-digit",
                  })}
                </strong>
              </div>
              <div>
                <span>Return</span>
                <strong>
                  {dateLabel(
                    new Date(
                      new Date(search.startsAt).getTime() +
                        search.days * 86400000,
                    ).toISOString(),
                  )}
                </strong>
              </div>
              <div>
                <span>
                  {money(selected.dailyRate)} PLN × {search.days}{" "}
                  {search.days === 1 ? "day" : "days"}
                </span>
                <strong>{money(selected.dailyRate * search.days)} PLN</strong>
              </div>
              <div className="summary-total">
                <span>Your total</span>
                <strong>
                  {money(selected.dailyRate * search.days)} <small>PLN</small>
                </strong>
              </div>
            </div>
            {modalError && (
              <p className="modal-error" role="alert">
                {modalError}
              </p>
            )}
            <button
              className="primary-button full-width"
              disabled={working}
              onClick={confirmBooking}
            >
              {working ? (
                <LoaderCircle className="spin" size={17} />
              ) : (
                <Check size={17} />
              )}
              Confirm reservation
            </button>
            <p className="reassurance">
              <ShieldCheck size={13} />
              No payment collected. Cancel before pickup.
            </p>
          </div>
        </Modal>
      )}

      {success && (
        <Modal title="You’re going places." onClose={() => setSuccess(null)}>
          <div className="success-content">
            <div className="success-icon">
              <Check size={32} />
            </div>
            <span className="eyebrow">IT’S OFFICIAL</span>
            <h3>Your journey is booked.</h3>
            <p>
              {success.carName} is yours from {dateLabel(success.startsAt)}.
              <br />
              We’ll take care of the details.
            </p>
            <div className="reference-box">
              <span>YOUR RESERVATION</span>
              <strong>{success.reference}</strong>
            </div>
            <button
              className="primary-button full-width"
              onClick={() => {
                setSuccess(null);
                changeTab("reservations");
              }}
            >
              View my reservations <ArrowRight size={16} />
            </button>
          </div>
        </Modal>
      )}

      {cancelling && (
        <Modal
          title="A change of plans?"
          onClose={() => {
            if (!working) setCancelling(null);
          }}
        >
          <div className="modal-content">
            <p>
              Cancel {cancelling.reference} for {cancelling.carName}? The car
              will become available for someone else’s next adventure.
            </p>
            {modalError && (
              <p className="modal-error" role="alert">
                {modalError}
              </p>
            )}
            <div className="modal-actions">
              <button
                className="secondary-button"
                disabled={working}
                onClick={() => setCancelling(null)}
              >
                Keep my journey
              </button>
              <button
                className="primary-button"
                disabled={working}
                onClick={confirmCancellation}
              >
                {working && <LoaderCircle className="spin" size={16} />}Yes,
                cancel reservation
              </button>
            </div>
          </div>
        </Modal>
      )}

      {managing && (
        <Modal
          title={`Manage ${managing.name}`}
          onClose={() => {
            if (!working) setManaging(null);
          }}
        >
          <form
            className="modal-content manage-form"
            onSubmit={async (e) => {
              e.preventDefault();
              const data = new FormData(e.currentTarget);
              setWorking(true);
              setModalError("");
              try {
                await api.updateFleet(
                  search.branchId,
                  managing.carType,
                  Number(data.get("capacity")),
                  Number(data.get("rate")),
                );
                setManaging(null);
                setRefresh((r) => r + 1);
                setToast("Fleet updated. Existing reservations are protected.");
              } catch (error) {
                setModalError((error as Error).message);
              } finally {
                setWorking(false);
              }
            }}
          >
            <p>
              {branch?.name}. Capacity changes are checked against every future
              confirmed reservation.
            </p>
            <label>
              Fleet capacity
              <input
                name="capacity"
                aria-label="Fleet capacity"
                type="number"
                required
                min="0"
                max="10000"
                defaultValue={managing.capacity}
              />
            </label>
            <label>
              Daily rate (PLN)
              <input
                name="rate"
                aria-label="Daily rate"
                type="number"
                required
                min="0.01"
                max="999999.99"
                step="0.01"
                defaultValue={managing.dailyRate}
              />
            </label>
            {modalError && (
              <p className="modal-error" role="alert">
                {modalError}
              </p>
            )}
            <button className="primary-button full-width" disabled={working}>
              {working ? (
                <LoaderCircle className="spin" size={17} />
              ) : (
                <Check size={17} />
              )}
              Save fleet changes
            </button>
          </form>
        </Modal>
      )}

      {showHelp && (
        <Modal title="The Drive way" onClose={() => setShowHelp(false)}>
          <div className="modal-content help-content">
            <div className="help-item">
              <ShieldCheck />
              <div>
                <h3>Clear from the start</h3>
                <p>
                  Your quoted total includes every rental day. Online payment is
                  not available.
                </p>
              </div>
            </div>
            <div className="help-item">
              <CalendarDays />
              <div>
                <h3>Plans can change</h3>
                <p>
                  Cancel a confirmed journey any time before pickup. Every
                  rental day is exactly 24 hours.
                </p>
              </div>
            </div>
            <div className="help-item">
              <CarFront />
              <div>
                <h3>A car for your kind of day</h3>
                <p>
                  Choose a category and we reserve your place in the fleet. A
                  specific vehicle is assigned at pickup.
                </p>
              </div>
            </div>
            <p className="workspace-explanation">
              Reservations use current fleet availability. Operators can manage
              inventory and inspect changes in Fleet studio.
            </p>
          </div>
        </Modal>
      )}
      {toast && (
        <div className="toast" role="status">
          <Check size={18} />
          <span>{toast}</span>
          <button
            aria-label="Dismiss notification"
            onClick={() => setToast("")}
          >
            <X size={15} />
          </button>
        </div>
      )}
    </div>
  );
}
