# Contributors

This project is part of the *TraVarT* research project. It is the plugin that
transforms DOPLER decision models to UVL and back.

## Maintainers

- Kevin Feichtinger — [ORCID: 0000-0003-1182-5377](https://orcid.org/0000-0003-1182-5377)

## Contributors

- Fabian Eger
- Hafiyyan Sayyid Fadhlillah
- Miriam Gaus
- Jakob Gretenkort
- Yannick Kraml
- Dario Romano
- Ferdinand Weber
- Kaan Berk Yaman

## Contributing

Pull requests and issues are welcome. Before you open a pull request, please:

1. Format the code with `mvn spotless:apply` (Java 25, it does not work with Java 27 yet).
2. Check names and Javadoc with `mvn checkstyle:check`.
3. Run the tests with `mvn verify`.

Some tests fail at the moment, because the UVL library writes `!(A)` instead of `!A`. Your change should not add new failures.
