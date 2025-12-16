
	import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;



	//===== 1. INTERFACE (Contract for evaluation) =====
	interface Evaluatable {
	public double evaluate(String userAnswer) throws Exception;
	}

	//===== 2. CUSTOM EXCEPTIONS =====
	class InvalidResponseException extends Exception {
	public InvalidResponseException(String message) {
	   super(message);
	}
	}

	class TimeExpiredException extends Exception {
	public TimeExpiredException(String message) {
	   super(message);
	}
	}

	//===== 3. TIMER SERVICE INTERFACES =====
	interface TimerListener {
	void onTick(int secondsLeft);
	}

	interface TimerService {
	void start(int minutes, TimerListener listener);
	void stop();
	}

	//===== 4. TIMER IMPLEMENTATION (single-line + stoppable) =====
	class CountdownTimerService implements TimerService {
	private volatile boolean stopped = false;   // flag to stop early

	@Override
	public void start(int minutes, TimerListener listener) {
	   int totalSeconds = minutes * 60;

	   new Thread(() -> {
	       try {
	           for (int remaining = totalSeconds; remaining >= 0; remaining--) {

	               if (stopped) {
	                   // exam finished early, stop timer
	                   return;
	               }

	               int mm = remaining / 60;
	               int ss = remaining % 60;

	               // single-line timer display
	               System.out.print("\rTime left: " + mm + "m " + ss + "s   ");

	               // notify listener (Observer)
	               listener.onTick(remaining);

	               if (remaining == 0) {
	                   System.out.println("\nTime is over!");
	                   throw new TimeExpiredException("Exam time finished");
	               }

	               Thread.sleep(1000);  // 1 second
	           }
	       } catch (TimeExpiredException e) {
	           // time finished, exam should stop from listener/engine side
	       } catch (InterruptedException e) {
	           Thread.currentThread().interrupt();
	       }
	   }).start();
	}

	@Override
	public void stop() {
	   stopped = true;
	}
	}

	//===== 5. BASE CLASS Question (ABSTRACT) =====
	abstract class Question implements Evaluatable {
	private String id;
	private String text;
	private double maxScore;

	public Question(String id, String text, double maxScore) {
	   this.id = id;
	   this.text = text;
	   this.maxScore = maxScore;
	}

	public String getId() {
	   return id;
	}

	public String getText() {
	   return text;
	}

	public double getMaxScore() {
	   return maxScore;
	}

	public abstract double evaluate(String userAnswer) throws InvalidResponseException;
	}

	//===== 6. MCQ QUESTION =====
	class MCQQuestion extends Question {
	private List<String> options;
	private int correctOptionIndex;
	private double negativeMark;

	public MCQQuestion(String id, String text, double maxScore,
	                  List<String> options, int correctIndex, double negativeMark) {
	   super(id, text, maxScore);
	   this.options = options;
	   this.correctOptionIndex = correctIndex;
	   this.negativeMark = negativeMark;
	}

	public void printOptions() {
	   System.out.println("Choose correct option:");
	   for (int i = 0; i < options.size(); i++) {
	       System.out.println("  " + (i + 1) + ") " + options.get(i));
	   }
	}

	@Override
	public double evaluate(String userAnswer) throws InvalidResponseException {
	   try {
	       int userChoice = Integer.parseInt(userAnswer.trim()) - 1;

	       if (userChoice == correctOptionIndex) {
	           return getMaxScore();
	       } else {
	           return negativeMark;
	       }
	   } catch (NumberFormatException e) {
	       throw new InvalidResponseException("Please enter a number (1, 2, 3)");
	   }
	}
	}

	//===== 7. SHORT ANSWER QUESTION =====
	class ShortAnswerQuestion extends Question {
	private String correctKeyword;

	public ShortAnswerQuestion(String id, String text, double maxScore, String keyword) {
	   super(id, text, maxScore);
	   this.correctKeyword = keyword.toLowerCase();
	}

	@Override
	public double evaluate(String userAnswer) throws InvalidResponseException {
	   if (userAnswer == null || userAnswer.trim().isEmpty()) {
	       throw new InvalidResponseException("Answer cannot be empty");
	   }

	   String userAnswerLower = userAnswer.toLowerCase();
	   if (userAnswerLower.contains(correctKeyword)) {
	       return getMaxScore();
	   } else {
	       return 0.0;
	   }
	}
	}

	//===== 8. EXAM ENGINE (uses TimerService) =====
	class ExamEngine {
	private List<Question> questionsList = new ArrayList<>();
	private Map<String, Double> studentScores = new HashMap<>();

	private CountdownTimerService timerService = new CountdownTimerService();
	private volatile boolean timeUp = false;

	public void addQuestion(Question question) {
	   questionsList.add(question);
	   System.out.println("Added question: " + question.getId());
	}

	public void startExam(int minutes) {
	   Scanner scanner = new Scanner(System.in);
	   double totalScore = 0.0;

	   System.out.println("Starting exam for " + minutes + " minute(s)...");

	   // start timer
	   timerService.start(minutes, (secondsLeft) -> {
	       if (secondsLeft == 0) {
	           timeUp = true;
	       }
	       // could autosave here every N seconds
	   });

	   for (int i = 0; i < questionsList.size(); i++) {

	       if (timeUp) {
	           System.out.println("\nTime is over. Remaining questions cannot be answered.");
	           break;
	       }

	       Question currentQuestion = questionsList.get(i);

	       System.out.println("\n========================");
	       System.out.println("Question " + (i + 1) + ": " + currentQuestion.getId());
	       System.out.println(currentQuestion.getText());

	       if (currentQuestion instanceof MCQQuestion) {
	           MCQQuestion mcq = (MCQQuestion) currentQuestion;
	           mcq.printOptions();
	       }

	       System.out.print("Your answer: ");
	       String userAnswer = scanner.nextLine();

	       if (timeUp) {
	           System.out.println("Time finished while answering. This answer will not be counted.");
	           break;
	       }

	       try {
	           double score = currentQuestion.evaluate(userAnswer);
	           studentScores.put(currentQuestion.getId(), score);
	           totalScore += score;
	           System.out.println("Score for this question: " + score);
	       } catch (InvalidResponseException error) {
	           System.out.println("ERROR: " + error.getMessage());
	           studentScores.put(currentQuestion.getId(), 0.0);
	       }
	   }

	   // exam finished (either by questions done or timeUp)
	   timerService.stop();  // stop timer thread so it no longer prints

	   System.out.println("\n========================");
	   System.out.println("EXAM COMPLETED!");
	   System.out.println("Your total score: " + totalScore);
	   System.out.println("========================");
	}
	}

	//===== 9. MAIN CLASS =====
	public class Main {
	public static void main(String[] args) {
	   ExamEngine exam = new ExamEngine();

	   List<String> mcqOptions = new ArrayList<>();
	   mcqOptions.add("2 bytes");
	   mcqOptions.add("4 bytes");  // Correct
	   mcqOptions.add("8 bytes");

	   MCQQuestion question1 = new MCQQuestion(
	           "Q1",
	           "What is the size of int in Java?",
	           1.0,
	           mcqOptions,
	           1,
	           -0.25
	   );

	   ShortAnswerQuestion question2 = new ShortAnswerQuestion(
	           "Q2",
	           "Name one key OOP concept",
	           2.0,
	           "inheritance"
	   );

	   exam.addQuestion(question1);
	   exam.addQuestion(question2);

	   // 1 minute for demo; change as needed
	   exam.startExam(1);
	}
	}

