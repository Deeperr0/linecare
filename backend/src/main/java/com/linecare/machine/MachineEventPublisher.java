package com.linecare.machine;

/** Sends a machine signal. It may arrive twice or out of order, and the receiver copes. */
public interface MachineEventPublisher {

	void publish(MachineEvent event);
}
