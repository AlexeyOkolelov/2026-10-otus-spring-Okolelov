package ru.otus.hw.command;

import lombok.RequiredArgsConstructor;
import org.springframework.shell.standard.ShellComponent;
import org.springframework.shell.standard.ShellMethod;
import ru.otus.hw.domain.Student;
import ru.otus.hw.domain.TestResult;
import ru.otus.hw.service.LocalizedIOService;
import ru.otus.hw.service.ResultService;
import ru.otus.hw.service.StudentService;
import ru.otus.hw.service.TestService;

@ShellComponent
@RequiredArgsConstructor
public class TestCommands {

    public static final String TEST_COMMANDS_PLEASE_LOGIN = "TestCommands.please.login";

    public static final String TEST_COMMANDS_LOGGED_IN = "TestCommands.logged.in";

    private final StudentService studentService;

    private final LocalizedIOService localizedIOService;

    private final TestService testService;

    private final ResultService resultService;

    private Student currentStudent;

    @ShellMethod(key = {"l", "login"}, value = "Login command")
    public void login() {
        currentStudent = studentService.determineCurrentStudent();
        localizedIOService.printFormattedLineLocalized(TEST_COMMANDS_LOGGED_IN, currentStudent.getFullName());
    }

    @ShellMethod(key = {"r", "run-test"}, value = "Run test command")
    public void runTest() {
        if (currentStudent == null) {
            localizedIOService.printLineLocalized(TEST_COMMANDS_PLEASE_LOGIN);
            return;
        }
        TestResult testResult = testService.executeTestFor(currentStudent);
        resultService.showResult(testResult);

    }
}
