import { useEffect, useRef, type ReactNode } from "react";
import {
  X,
  Check,
  ArrowUpRight,
  Users,
  BriefcaseBusiness,
  Gauge,
  Fuel,
} from "lucide-react";
import CarIllustration from "./CarIllustration";
import { dateLabel, money, type Booking, type Fleet } from "./api";

export function Modal({
  title,
  onClose,
  children,
}: {
  title: string;
  onClose: () => void;
  children: ReactNode;
}) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    const dialog = ref.current!;
    dialog.showModal();
    return () => {
      if (dialog.open) dialog.close();
    };
  }, []);
  return (
    <dialog
      ref={ref}
      className="modal"
      aria-label={title}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal-header">
        <h2>{title}</h2>
        <button
          className="icon-button"
          aria-label="Close dialog"
          onClick={onClose}
        >
          <X size={20} />
        </button>
      </div>
      {children}
    </dialog>
  );
}

export function FleetCard({
  car,
  days,
  onReserve,
  onManage,
}: {
  car: Fleet;
  days: number;
  onReserve: () => void;
  onManage?: () => void;
}) {
  return (
    <article className={`fleet-card ${car.carType.toLowerCase()}`}>
      <div className="car-preview">
        <span className="category-label">
          {car.carType === "SUV"
            ? "SUV"
            : car.carType === "VAN"
              ? "People mover"
              : "Sedan"}
        </span>
        <span
          className={`availability ${car.available === 0 ? "sold-out" : ""}`}
        >
          <i />
          {car.available ? `${car.available} available` : "Fully booked"}
        </span>
        <CarIllustration type={car.carType} />
      </div>
      <div className="fleet-card-body">
        <div className="card-title">
          <h3>{car.name}</h3>
          <span className="fuel-tag">{car.fuel}</span>
        </div>
        <p className="tagline">{car.tagline}</p>
        <div className="car-specs">
          <span>
            <Users size={15} />
            {car.seats} seats
          </span>
          <span>
            <BriefcaseBusiness size={15} />
            {car.bags} bags
          </span>
          <span>
            <Gauge size={15} />
            {car.transmission}
          </span>
        </div>
        <div className="card-bottom">
          <div>
            <strong>
              {money(car.dailyRate)} <small>PLN</small>
            </strong>
            <span> / day</span>
            <p>
              {money(car.dailyRate * days)} PLN for {days}{" "}
              {days === 1 ? "day" : "days"}
            </p>
          </div>
          {onManage ? (
            <button className="reserve-button" onClick={onManage}>
              Manage <ArrowUpRight size={17} />
            </button>
          ) : (
            <button
              className="reserve-button"
              disabled={!car.available}
              onClick={onReserve}
            >
              {car.available ? "Reserve" : "Unavailable"}
              <ArrowUpRight size={17} />
            </button>
          )}
        </div>
      </div>
    </article>
  );
}

export function BookingCard({
  booking,
  onCancel,
}: {
  booking: Booking;
  onCancel: () => void;
}) {
  const completed =
    booking.status === "CONFIRMED" && new Date(booking.endsAt) < new Date();
  const active =
    booking.status === "CONFIRMED" &&
    new Date(booking.startsAt) <= new Date() &&
    !completed;
  const label =
    booking.status === "CANCELLED"
      ? "Cancelled"
      : completed
        ? "Completed"
        : active
          ? "In progress"
          : "Confirmed";
  return (
    <article className="booking-card">
      <div className={`booking-art ${booking.carType.toLowerCase()}`}>
        <CarIllustration type={booking.carType} />
      </div>
      <div className="booking-info">
        <div className="booking-heading">
          <span className="eyebrow">{booking.reference}</span>
          <span className={`status ${label.toLowerCase().replace(" ", "-")}`}>
            {label === "Confirmed" && <Check size={12} />} {label}
          </span>
        </div>
        <h3>{booking.carName}</h3>
        <p>
          {booking.branchName} <span>·</span> {booking.days}{" "}
          {booking.days === 1 ? "day" : "days"}
        </p>
        <div className="booking-dates">
          <span>
            <small>PICKUP</small>
            {dateLabel(booking.startsAt)}
          </span>
          <span className="date-arrow">→</span>
          <span>
            <small>RETURN</small>
            {dateLabel(booking.endsAt)}
          </span>
        </div>
      </div>
      <div className="booking-price">
        <strong>
          {money(booking.totalPrice)} <small>PLN</small>
        </strong>
        <span>Total, all included</span>
        {label === "Confirmed" && (
          <button className="text-button muted" onClick={onCancel}>
            Cancel reservation
          </button>
        )}
      </div>
    </article>
  );
}

export function EmptyState({
  title,
  children,
}: {
  title: string;
  children: ReactNode;
}) {
  return (
    <div className="empty-state">
      <Fuel size={32} />
      <h3>{title}</h3>
      <p>{children}</p>
    </div>
  );
}
