package care.queue.db_models;

public interface EmergencyQueueLengthItem {

    int getId();

    String getName();

    String getCity();

    long getQueueLength();
}